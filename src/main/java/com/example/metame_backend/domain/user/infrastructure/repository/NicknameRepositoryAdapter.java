package com.example.metame_backend.domain.user.infrastructure.repository;

import com.example.metame_backend.domain.user.application.port.out.NicknameRepositoryPort;
import com.example.metame_backend.domain.user.domain.Nickname;
import com.example.metame_backend.domain.user.domain.NicknameType;
import com.example.metame_backend.domain.user.infrastructure.entity.NicknameEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class NicknameRepositoryAdapter implements NicknameRepositoryPort {

    private final JpaNicknameRepository jpaNicknameRepository;

    @Override
    public Page<Nickname> findByUserId(UUID userId, Pageable pageable) {
        return jpaNicknameRepository.findByUserId(userId, pageable).map(NicknameEntity::toDomain);
    }

    @Override
    public Page<Nickname> findByUserIdAndNicknameType(UUID userId, NicknameType type, Pageable pageable) {
        return jpaNicknameRepository.findByUserIdAndNicknameType(userId, type, pageable).map(NicknameEntity::toDomain);
    }

    @Override
    public Nickname save(Nickname nickname) {
        return jpaNicknameRepository.save(NicknameEntity.fromDomain(nickname)).toDomain();
    }

    @Override
    public void deleteByUserId(UUID userId) {
        jpaNicknameRepository.deleteByUserId(userId);
    }
}
