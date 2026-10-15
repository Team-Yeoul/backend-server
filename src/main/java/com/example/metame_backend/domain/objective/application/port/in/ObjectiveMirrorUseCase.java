package com.example.metame_backend.domain.objective.application.port.in;

import com.example.metame_backend.domain.objective.presentation.dto.request.CreateObjectiveMirrorRequest;
import com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorListResponse;
import com.example.metame_backend.domain.objective.presentation.dto.response.ObjectiveMirrorResponse;

import java.util.UUID;

public interface ObjectiveMirrorUseCase {

    ObjectiveMirrorResponse createObjectiveMirror(UUID userId, CreateObjectiveMirrorRequest request);

    ObjectiveMirrorResponse getObjectiveMirror(UUID userId, UUID mirrorId);

    ObjectiveMirrorListResponse listObjectiveMirrors(UUID userId, int page, int size);
}
