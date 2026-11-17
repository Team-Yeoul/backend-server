package com.example.metame_backend.domain.counseling.presentation.controller;

import com.example.metame_backend.global.consent.SensitiveConsentRequired;
import com.example.metame_backend.domain.counseling.application.port.in.ChatBranchUseCase;
import com.example.metame_backend.domain.counseling.domain.ChatBranch;
import com.example.metame_backend.domain.counseling.presentation.dto.request.CreateBranchRequest;
import com.example.metame_backend.domain.counseling.presentation.dto.response.BranchResponse;
import com.example.metame_backend.global.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@SensitiveConsentRequired
@RequestMapping("/v1/counseling-sessions/{sessionId}/branches")
@RequiredArgsConstructor
public class CounselingBranchController {

    private final ChatBranchUseCase chatBranchUseCase;

    @PostMapping
    public ResponseEntity<BranchResponse> createBranch(
            @PathVariable UUID sessionId,
            @Valid @RequestBody CreateBranchRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ChatBranch branch = chatBranchUseCase.createBranch(userDetails.getUserId(), sessionId, request.forkMessageId());
        return ResponseEntity.status(HttpStatus.CREATED).body(BranchResponse.of(branch));
    }

    @GetMapping
    public ResponseEntity<List<BranchResponse>> listBranches(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        List<BranchResponse> branches = chatBranchUseCase.listBranches(userDetails.getUserId(), sessionId).stream()
                .map(BranchResponse::of)
                .toList();
        return ResponseEntity.ok(branches);
    }

    @PutMapping("/{branchId}/activate")
    public ResponseEntity<Void> activateBranch(
            @PathVariable UUID sessionId,
            @PathVariable UUID branchId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        chatBranchUseCase.activateBranch(userDetails.getUserId(), sessionId, branchId);
        return ResponseEntity.noContent().build();
    }
}
