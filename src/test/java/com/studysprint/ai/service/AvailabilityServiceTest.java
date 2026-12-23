package com.studysprint.ai.service;

import com.studysprint.ai.dto.availability.WeeklyAvailabilityRequest;
import com.studysprint.ai.exception.BadRequestException;
import com.studysprint.ai.repository.WeeklyAvailabilityRepository;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceTest {

    @Mock private WeeklyAvailabilityRepository availabilityRepository;
    @Mock private CurrentUserService currentUserService;
    @InjectMocks private AvailabilityService availabilityService;

    @Test
    void overlappingSlotsAreRejected() {
        when(currentUserService.getCurrentUser()).thenReturn(User.builder().id(UUID.randomUUID()).build());
        WeeklyAvailabilityRequest req = new WeeklyAvailabilityRequest(List.of(
                new WeeklyAvailabilityRequest.DayAvailabilityDto(
                        DayOfWeek.MONDAY, true, BigDecimal.valueOf(3.0), 15,
                        List.of(
                                new WeeklyAvailabilityRequest.SlotDto(LocalTime.of(9, 0), LocalTime.of(11, 0), "Morning"),
                                new WeeklyAvailabilityRequest.SlotDto(LocalTime.of(10, 30), LocalTime.of(12, 0), "Late Morning")
                        )
                )
        ));

        assertThatThrownBy(() -> availabilityService.updateAvailability(req))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Overlapping time slots");
    }

    @Test
    void maxHoursExceedingConfiguredSlotsAreRejected() {
        when(currentUserService.getCurrentUser()).thenReturn(User.builder().id(UUID.randomUUID()).build());
        WeeklyAvailabilityRequest req = new WeeklyAvailabilityRequest(List.of(
                new WeeklyAvailabilityRequest.DayAvailabilityDto(
                        DayOfWeek.TUESDAY, true, BigDecimal.valueOf(4.0), 10,
                        List.of(new WeeklyAvailabilityRequest.SlotDto(LocalTime.of(18, 0), LocalTime.of(20, 0), "Evening"))
                )
        ));

        assertThatThrownBy(() -> availabilityService.updateAvailability(req))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("exceed total configured slot duration");
    }
}
