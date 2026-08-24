package com.example.metame_backend.domain.dictionary.application.port.in;

import com.example.metame_backend.domain.dictionary.domain.MonsterSortType;
import com.example.metame_backend.domain.dictionary.presentation.dto.response.MonsterListResponse;
import com.example.metame_backend.domain.dictionary.presentation.dto.response.UserMonsterListResponse;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;

import java.util.UUID;

public interface DictionaryUseCase {

    MonsterListResponse listMirrorMonsters(int page, int size);

    UserMonsterListResponse listMyMonsters(UUID userId, int page, int size, MonsterCategory category, MonsterSortType sort);
}
