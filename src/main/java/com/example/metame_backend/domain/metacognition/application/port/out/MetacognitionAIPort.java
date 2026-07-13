package com.example.metame_backend.domain.metacognition.application.port.out;

import com.example.metame_backend.domain.metacognition.domain.MetacognitionTag;

import java.util.List;

public interface MetacognitionAIPort {

    List<MetacognitionTag> analyze(String text);
}
