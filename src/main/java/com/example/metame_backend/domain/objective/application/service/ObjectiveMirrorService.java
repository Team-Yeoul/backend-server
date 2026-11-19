package com.example.metame_backend.domain.objective.application.service;

import com.example.metame_backend.domain.diary.application.port.out.DailyRecordRepositoryPort;
import com.example.metame_backend.domain.objective.application.port.in.ObjectiveMirrorUseCase;
import com.example.metame_backend.domain.objective.application.port.out.MirrorMonsterDetectionRepositoryPort;
import com.example.metame_backend.domain.objective.application.port.out.MirrorMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAIPort;
import com.example.metame_backend.domain.objective.application.port.out.ObjectiveAnalysisResult;
import com.example.metame_backend.domain.objective.application.port.out.ObjectiveMirrorRepositoryPort;
import com.example.metame_backend.domain.objective.application.port.out.UserMonsterRepositoryPort;
import com.example.metame_backend.domain.objective.domain.ConditionType;
import com.example.metame_backend.domain.objective.domain.MirrorMonster;
import com.example.metame_backend.domain.objective.domain.MirrorMonsterDetection;
import com.example.metame_backend.domain.objective.domain.MonsterCode;
import com.example.metame_backend.domain.objective.domain.ObjectiveMirror;
import com.example.metame_backend.domain.objective.domain.UserMonster;
import com.example.metame_backend.domain.objective.presentation.dto.base.MirrorMonsterDetectionDto;
import com.example.metame_backend.domain.objective.presentation.dto.request.CreateObjectiveMirrorRequest;
import com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorListResponse;
import com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorResponse;
import com.example.metame_backend.global.exception.BusinessException;
import com.example.metame_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ObjectiveMirrorService implements ObjectiveMirrorUseCase {

    private final ObjectiveMirrorRepositoryPort objectiveMirrorRepository;
    private final MirrorMonsterRepositoryPort mirrorMonsterRepository;
    private final MirrorMonsterDetectionRepositoryPort mirrorMonsterDetectionRepository;
    private final UserMonsterRepositoryPort userMonsterRepository;
    private final ObjectiveAIPort objectiveAIPort;
    private final DailyRecordRepositoryPort dailyRecordRepository;
    private final TransactionOperations transactionOperations;

    /**
     * 1) 확인(짧은 읽기 트랜잭션): 기록이 이 사용자의 것인지
     * 2) AI 분석(트랜잭션·커넥션 없음): 객관화 문장(Flow 또는 Claude)과 몬스터 태그
     * 3) 저장(짧은 트랜잭션): 미러, 감지 결과, 도감
     * AI 응답을 기다리는 동안 DB 커넥션을 잡지 않는다.
     */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ObjectiveMirrorResponse createObjectiveMirror(UUID userId, CreateObjectiveMirrorRequest request) {
        transactionOperations.executeWithoutResult(status -> dailyRecordRepository.findById(request.recordId())
                .filter(record -> record.getUserId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND)));

        ObjectiveAnalysisResult analysis = objectiveAIPort.analyze(request.originalEmotion());
        // 객관화 문장을 만들지 못했으면 원문이나 빈 값을 객관화 결과처럼 저장하지 않고 실패로 응답한다 (사용자가 다시 시도)
        if (analysis.objectiveFact() == null || analysis.objectiveFact().isBlank()) {
            log.warn("Objective analysis produced no usable fact: userId={}, recordId={}", userId, request.recordId());
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "객관화 문장을 만들지 못했습니다. 잠시 후 다시 시도해주세요.");
        }

        ObjectiveMirrorResponse response;
        try {
            response = transactionOperations.execute(status -> save(userId, request, analysis));
        } catch (DataIntegrityViolationException e) {
            // 같은 사용자의 다른 요청이 같은 몬스터를 먼저 처음 잡아 도감 행(user_id, monster_id 유일)을 만들었다.
            // 앞 시도는 통째로 롤백됐으므로 한 번만 다시 저장한다. 이번에는 그 행을 잠그고 개수를 올린다
            response = transactionOperations.execute(status -> save(userId, request, analysis));
        }
        log.info("ObjectiveMirror created: userId={}, mirrorId={}", userId, response.mirror().mirrorId());
        return response;
    }

    private ObjectiveMirrorResponse save(UUID userId, CreateObjectiveMirrorRequest request, ObjectiveAnalysisResult analysis) {
        ObjectiveMirror mirror = objectiveMirrorRepository.save(ObjectiveMirror.builder()
                .userId(userId)
                .recordId(request.recordId())
                .originalEmotion(request.originalEmotion())
                .objectiveFact(analysis.objectiveFact())
                .build());
        return ObjectiveMirrorResponse.of(mirror, detectMonsters(userId, mirror, analysis.tagOccurrences()));
    }

    @Override
    public ObjectiveMirrorResponse getObjectiveMirror(UUID userId, UUID mirrorId) {
        ObjectiveMirror mirror = objectiveMirrorRepository.findById(mirrorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.OBJECTIVE_MIRROR_NOT_FOUND));
        if (!mirror.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        List<MirrorMonsterDetectionDto> detections = mirrorMonsterDetectionRepository.findByMirrorId(mirrorId).stream()
                .map(detection -> MirrorMonsterDetectionDto.of(detection, findMonster(detection.getMonsterId())))
                .toList();
        return ObjectiveMirrorResponse.of(mirror, detections);
    }

    @Override
    public ObjectiveMirrorListResponse listObjectiveMirrors(UUID userId, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        var pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ObjectiveMirrorListResponse.of(objectiveMirrorRepository.findAllByUserId(userId, pageable));
    }

    private List<MirrorMonsterDetectionDto> detectMonsters(UUID userId, ObjectiveMirror mirror, Map<MonsterCode, Integer> tagOccurrences) {
        if (tagOccurrences.isEmpty()) {
            return List.of();
        }

        List<MirrorMonsterDetectionDto> unlocked = new ArrayList<>();
        for (MirrorMonster monster : mirrorMonsterRepository.findAllByConditionType(ConditionType.PATTERN_COUNT)) {
            int matchedCount = monster.getConditionTags().stream()
                    .mapToInt(tag -> tagOccurrences.getOrDefault(tag, 0))
                    .max()
                    .orElse(0);
            if (matchedCount < monster.getMinCount()) {
                continue;
            }

            MirrorMonsterDetection detection = mirrorMonsterDetectionRepository.save(MirrorMonsterDetection.builder()
                    .mirrorId(mirror.getMirrorId())
                    .monsterId(monster.getMonsterId())
                    .detectedMonsterCount(matchedCount)
                    .build());
            upsertUserMonster(userId, monster);
            unlocked.add(MirrorMonsterDetectionDto.of(detection, monster));
        }
        return unlocked;
    }

    private void upsertUserMonster(UUID userId, MirrorMonster monster) {
        UserMonster existing = userMonsterRepository.findByUserIdAndMonsterId(userId, monster.getMonsterId())
                .orElse(null);
        UserMonster updated = UserMonster.capture(
                existing == null ? null : existing.getUserMonsterId(),
                userId,
                monster.getMonsterId(),
                existing == null ? 0 : existing.getMonsterCount(),
                monster);
        userMonsterRepository.save(updated);
    }

    private MirrorMonster findMonster(UUID monsterId) {
        return mirrorMonsterRepository.findById(monsterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MIRROR_MONSTER_NOT_FOUND));
    }
}
