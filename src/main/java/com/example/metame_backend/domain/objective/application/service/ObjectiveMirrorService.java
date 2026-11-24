package com.example.metame_backend.domain.objective.application.service;

import com.example.metame_backend.domain.notification.application.port.in.NotificationUseCase;
import com.example.metame_backend.domain.notification.domain.NotificationType;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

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
    private final TransactionTemplate transactionTemplate;
    private final NotificationUseCase notificationUseCase;

    /**
     * 객관화 미러를 만든다. AI 분석은 트랜잭션 밖에서 먼저 수행하고, 미러 저장과 몬스터 판정만 한 트랜잭션에서 한다.
     */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ObjectiveMirrorResponse createObjectiveMirror(UUID userId, CreateObjectiveMirrorRequest request) {
        dailyRecordRepository.findById(request.recordId())
                .filter(record -> record.getUserId().equals(userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.DIARY_RECORD_NOT_FOUND));

        ObjectiveAnalysisResult analysis = objectiveAIPort.analyze(request.originalEmotion());
        // 객관화 문장을 만들지 못했으면 원문이나 빈 값을 객관화 결과처럼 저장하지 않고 실패로 응답한다 (사용자가 다시 시도)
        if (analysis.objectiveFact() == null || analysis.objectiveFact().isBlank()) {
            log.warn("Objective analysis produced no usable fact: userId={}, recordId={}", userId, request.recordId());
            throw new BusinessException(ErrorCode.EXTERNAL_LLM_FAILED, "객관화 문장을 만들지 못했습니다. 잠시 후 다시 시도해주세요.");
        }

        return transactionTemplate.execute(status -> {
            ObjectiveMirror mirror = objectiveMirrorRepository.save(ObjectiveMirror.builder()
                    .userId(userId)
                    .recordId(request.recordId())
                    .originalEmotion(request.originalEmotion())
                    .objectiveFact(analysis.objectiveFact())
                    .build());

            List<MirrorMonsterDetectionDto> unlockedMonsters = detectMonsters(userId, mirror, analysis.tagOccurrences());

            log.info("ObjectiveMirror created: userId={}, mirrorId={}", userId, mirror.getMirrorId());
            return ObjectiveMirrorResponse.of(mirror, unlockedMonsters);
        });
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
            // 아이콘 이미지가 없는 몬스터(아직 그림이 없는 종)는 감지·포획하지 않는다. 앱에 그림 없이 보이면 안 된다.
            if (monster.getIconUrl() == null || monster.getIconUrl().isBlank()) {
                continue;
            }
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
        if (existing == null) {
            notificationUseCase.record(userId, NotificationType.COGNI_FOUND,
                    "새로운 코그니를 발견했어요", "객관화 기록에서 새 코그니가 나타났어요.", monster.getMonsterId().toString());
        }
    }

    private MirrorMonster findMonster(UUID monsterId) {
        return mirrorMonsterRepository.findById(monsterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MIRROR_MONSTER_NOT_FOUND));
    }
}
