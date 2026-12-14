package com.wodtracker.wods.service;

import com.wodtracker.wods.repository.BenchmarkResultRepository;
import com.wodtracker.wods.repository.PersonalRecordRepository;
import com.wodtracker.wods.repository.WodProposalRepository;
import com.wodtracker.wods.repository.WodResultRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Removes everything that belongs to a user when user-service deletes them (RF-15). */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserDataService {

    private final WodResultRepository resultRepository;
    private final BenchmarkResultRepository benchmarkResultRepository;
    private final PersonalRecordRepository personalRecordRepository;
    private final WodProposalRepository proposalRepository;

    /**
     * Deletes the user's WOD results, benchmark results, personal records and proposals in a single transaction.
     * WODs created from their approved proposals belong to the box and are kept. Idempotent.
     */
    @Transactional
    public void deleteAllFor(Long userId) {
        int results = resultRepository.deleteByUserId(userId);
        int benchmarkResults = benchmarkResultRepository.deleteByUserId(userId);
        int records = personalRecordRepository.deleteByUserId(userId);
        int proposals = proposalRepository.deleteByUserId(userId);
        log.info("Data of user {} deleted: {} WOD results, {} benchmark results, {} personal records, {} proposals",
                userId, results, benchmarkResults, records, proposals);
    }
}
