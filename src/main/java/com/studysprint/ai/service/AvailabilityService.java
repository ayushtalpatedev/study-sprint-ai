package com.studysprint.ai.service;

import com.studysprint.ai.dto.availability.WeeklyAvailabilityRequest;
import com.studysprint.ai.dto.availability.WeeklyAvailabilityResponse;
import com.studysprint.ai.entity.AvailabilitySlot;
import com.studysprint.ai.entity.User;
import com.studysprint.ai.entity.WeeklyAvailability;
import com.studysprint.ai.exception.BadRequestException;
import com.studysprint.ai.repository.WeeklyAvailabilityRepository;
import com.studysprint.ai.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AvailabilityService {

    private final WeeklyAvailabilityRepository availabilityRepository;
    private final CurrentUserService currentUserService;

    @Transactional(readOnly = true)
    public WeeklyAvailabilityResponse getAvailability() {
        UUID userId = currentUserService.getCurrentUserId();
        List<WeeklyAvailability> records = availabilityRepository.findByUserIdWithSlots(userId);
        return buildResponse(records.isEmpty() ? defaultTemplates() : records);
    }

    @Transactional(readOnly = true)
    public List<WeeklyAvailability> getEntitiesForUser(UUID userId) {
        List<WeeklyAvailability> records = availabilityRepository.findByUserIdWithSlots(userId);
        if (records.isEmpty()) {
            return defaultTemplates();
        }
        return records.stream()
                .sorted(Comparator.comparing(WeeklyAvailability::getDayOfWeek))
                .toList();
    }

    @Transactional
    public WeeklyAvailabilityResponse updateAvailability(WeeklyAvailabilityRequest request) {
        User user = currentUserService.getCurrentUser();
        Set<DayOfWeek> seenDays = new HashSet<>();

        for (WeeklyAvailabilityRequest.DayAvailabilityDto day : request.days()) {
            if (!seenDays.add(day.dayOfWeek())) {
                throw new BadRequestException("Duplicate entry for " + day.dayOfWeek());
            }
            validateDay(day);
        }

        List<WeeklyAvailability> existing = availabilityRepository.findByUserIdWithSlots(user.getId());
        Map<DayOfWeek, WeeklyAvailability> existingMap = new EnumMap<>(DayOfWeek.class);
        for (WeeklyAvailability item : existing) {
            existingMap.put(item.getDayOfWeek(), item);
        }

        List<WeeklyAvailability> saved = new ArrayList<>();
        for (WeeklyAvailabilityRequest.DayAvailabilityDto dayDto : request.days()) {
            WeeklyAvailability entity = existingMap.getOrDefault(dayDto.dayOfWeek(),
                    WeeklyAvailability.builder().user(user).dayOfWeek(dayDto.dayOfWeek()).build());

            entity.setEnabled(dayDto.enabled());
            entity.setMaxStudyHours(dayDto.enabled() ? dayDto.maxStudyHours() : BigDecimal.ZERO);
            entity.setPreferredBreakMinutes(dayDto.preferredBreakMinutes());
            entity.getSlots().clear();

            if (dayDto.enabled() && dayDto.slots() != null) {
                for (WeeklyAvailabilityRequest.SlotDto slotDto : dayDto.slots()) {
                    entity.getSlots().add(AvailabilitySlot.builder()
                            .weeklyAvailability(entity)
                            .startTime(slotDto.startTime())
                            .endTime(slotDto.endTime())
                            .label(slotDto.label() != null ? slotDto.label().trim() : null)
                            .build());
                }
            }
            saved.add(availabilityRepository.save(entity));
        }

        return buildResponse(saved);
    }

    private void validateDay(WeeklyAvailabilityRequest.DayAvailabilityDto day) {
        if (!day.enabled()) {
            return;
        }
        if (day.maxStudyHours().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Enabled day " + day.dayOfWeek() + " must allow more than 0 study hours.");
        }
        List<WeeklyAvailabilityRequest.SlotDto> slots = day.slots() == null ? List.of() :
                day.slots().stream()
                        .sorted(Comparator.comparing(WeeklyAvailabilityRequest.SlotDto::startTime))
                        .toList();

        long totalSlotMinutes = 0;
        for (int i = 0; i < slots.size(); i++) {
            WeeklyAvailabilityRequest.SlotDto current = slots.get(i);
            if (!current.endTime().isAfter(current.startTime())) {
                throw new BadRequestException("Time slot end time must be after start time on " + day.dayOfWeek() + ".");
            }
            if (i > 0) {
                WeeklyAvailabilityRequest.SlotDto previous = slots.get(i - 1);
                if (current.startTime().isBefore(previous.endTime())) {
                    throw new BadRequestException("Overlapping time slots detected on " + day.dayOfWeek()
                            + " (" + previous.startTime() + "-" + previous.endTime()
                            + " overlaps " + current.startTime() + "-" + current.endTime() + ").");
                }
            }
            totalSlotMinutes += Duration.between(current.startTime(), current.endTime()).toMinutes();
        }

        if (!slots.isEmpty()) {
            double slotHours = totalSlotMinutes / 60.0;
            if (day.maxStudyHours().doubleValue() > slotHours + 0.01) {
                throw new BadRequestException(String.format(
                        "Max study hours (%.2fh) on %s exceed total configured slot duration (%.2fh).",
                        day.maxStudyHours().doubleValue(), day.dayOfWeek(), slotHours
                ));
            }
        }
    }

    private WeeklyAvailabilityResponse buildResponse(List<WeeklyAvailability> records) {
        Map<DayOfWeek, WeeklyAvailability> byDay = new EnumMap<>(DayOfWeek.class);
        for (WeeklyAvailability w : records) {
            byDay.put(w.getDayOfWeek(), w);
        }

        List<WeeklyAvailabilityResponse.DayAvailabilityResponse> days = new ArrayList<>();
        BigDecimal totalHours = BigDecimal.ZERO;
        int activeDays = 0;

        for (DayOfWeek dow : DayOfWeek.values()) {
            WeeklyAvailability w = byDay.get(dow);
            if (w == null) {
                days.add(new WeeklyAvailabilityResponse.DayAvailabilityResponse(
                        dow, false, BigDecimal.ZERO, 15, List.of()
                ));
                continue;
            }
            List<WeeklyAvailabilityResponse.SlotResponse> slots = w.getSlots().stream()
                    .sorted(Comparator.comparing(AvailabilitySlot::getStartTime))
                    .map(s -> new WeeklyAvailabilityResponse.SlotResponse(s.getStartTime(), s.getEndTime(), s.getLabel()))
                    .toList();
            if (w.isEnabled()) {
                totalHours = totalHours.add(w.getMaxStudyHours());
                activeDays++;
            }
            days.add(new WeeklyAvailabilityResponse.DayAvailabilityResponse(
                    dow, w.isEnabled(), w.getMaxStudyHours().setScale(2, RoundingMode.HALF_UP),
                    w.getPreferredBreakMinutes(), slots
            ));
        }

        return new WeeklyAvailabilityResponse(days, totalHours.setScale(2, RoundingMode.HALF_UP), activeDays);
    }

    private List<WeeklyAvailability> defaultTemplates() {
        List<WeeklyAvailability> defaults = new ArrayList<>();
        for (DayOfWeek dow : DayOfWeek.values()) {
            boolean enabled = dow != DayOfWeek.SUNDAY;
            WeeklyAvailability wa = WeeklyAvailability.builder()
                    .dayOfWeek(dow)
                    .enabled(enabled)
                    .maxStudyHours(enabled ? BigDecimal.valueOf(3.0) : BigDecimal.ZERO)
                    .preferredBreakMinutes(15)
                    .slots(new ArrayList<>())
                    .build();
            if (enabled) {
                wa.getSlots().add(AvailabilitySlot.builder()
                        .weeklyAvailability(wa)
                        .startTime(LocalTime.of(18, 0))
                        .endTime(LocalTime.of(21, 0))
                        .label("Evening Session")
                        .build());
            }
            defaults.add(wa);
        }
        return defaults;
    }
}
