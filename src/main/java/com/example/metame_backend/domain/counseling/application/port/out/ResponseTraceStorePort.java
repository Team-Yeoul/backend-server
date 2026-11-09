package com.example.metame_backend.domain.counseling.application.port.out;

import com.example.metame_backend.domain.counseling.domain.trace.ResponseTrace;

public interface ResponseTraceStorePort {

    void save(ResponseTrace trace);
}
