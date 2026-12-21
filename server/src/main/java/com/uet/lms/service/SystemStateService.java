package com.uet.lms.service;

import com.uet.lms.model.SystemState;
import com.uet.lms.repository.SystemStateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SystemStateService {
    public static final String STATE_ID = "lms";

    private final SystemStateRepository systemStateRepository;

    @Value("${lms.auth-epoch:1}")
    private long seedEpoch;

    public long currentEpoch() {
        return systemStateRepository.findById(STATE_ID)
                .map(SystemState::getAuthEpoch)
                .orElseGet(this::init);
    }

    public long init() {
        SystemState state = SystemState.builder().id(STATE_ID).authEpoch(seedEpoch).build();
        systemStateRepository.save(state);
        return seedEpoch;
    }

    public long incrementEpoch() {
        SystemState state = systemStateRepository.findById(STATE_ID)
                .orElse(SystemState.builder().id(STATE_ID).authEpoch(seedEpoch).build());
        state.setAuthEpoch(state.getAuthEpoch() + 1);
        systemStateRepository.save(state);
        return state.getAuthEpoch();
    }
}
