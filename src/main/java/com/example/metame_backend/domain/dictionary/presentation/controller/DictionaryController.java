package com.example.metame_backend.domain.dictionary.presentation.controller;

import com.example.metame_backend.domain.dictionary.application.port.in.DictionaryUseCase;
import com.example.metame_backend.domain.dictionary.domain.MonsterSortType;
import com.example.metame_backend.domain.dictionary.presentation.dto.response.MonsterListResponse;
import com.example.metame_backend.domain.dictionary.presentation.dto.response.UserMonsterListResponse;
import com.example.metame_backend.domain.objective.domain.MonsterCategory;
import com.example.metame_backend.global.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class DictionaryController {

    private final DictionaryUseCase dictionaryUseCase;

    @GetMapping("/mirror-monsters")
    public ResponseEntity<MonsterListResponse> listMirrorMonsters(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(dictionaryUseCase.listMirrorMonsters(page, size));
    }

    @GetMapping("/users/me/monsters")
    public ResponseEntity<UserMonsterListResponse> listMyMonsters(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) MonsterCategory category,
            @RequestParam(defaultValue = "RARITY_DESC") MonsterSortType sort,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(
                dictionaryUseCase.listMyMonsters(userDetails.getUserId(), page, size, category, sort));
    }
}
