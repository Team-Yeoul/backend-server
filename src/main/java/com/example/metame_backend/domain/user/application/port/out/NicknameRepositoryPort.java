package com.example.metame_backend.domain.user.application.port.out;

import com.example.metame_backend.domain.user.domain.Nickname;
import com.example.metame_backend.domain.user.domain.NicknameType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface NicknameRepositoryPort {

    Page<Nickname> findByUserId(UUID userId, Pageable pageable);

    Page<Nickname> findByUserIdAndNicknameType(UUID userId, NicknameType type, Pageable pageable);

    Nickname save(Nickname nickname);

    void deleteByUserId(UUID userId);
}
