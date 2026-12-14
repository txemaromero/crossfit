package com.wodtracker.wods.service;

import static org.mockito.Mockito.verify;

import com.wodtracker.wods.repository.BenchmarkResultRepository;
import com.wodtracker.wods.repository.PersonalRecordRepository;
import com.wodtracker.wods.repository.WodProposalRepository;
import com.wodtracker.wods.repository.WodResultRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserDataServiceTest {

    @Mock
    private WodResultRepository resultRepository;
    @Mock
    private BenchmarkResultRepository benchmarkResultRepository;
    @Mock
    private PersonalRecordRepository personalRecordRepository;
    @Mock
    private WodProposalRepository proposalRepository;

    @InjectMocks
    private UserDataService service;

    @Test
    void deletesEveryKindOfDataOfTheUser() {
        service.deleteAllFor(5L);

        verify(resultRepository).deleteByUserId(5L);
        verify(benchmarkResultRepository).deleteByUserId(5L);
        verify(personalRecordRepository).deleteByUserId(5L);
        verify(proposalRepository).deleteByUserId(5L);
    }
}
