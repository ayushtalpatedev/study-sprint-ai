package com.studysprint.ai.service;

import com.studysprint.ai.dto.profile.StudentProfileRequest;
import com.studysprint.ai.dto.profile.StudentProfileResponse;
import com.studysprint.ai.entity.StudentProfile;
import com.studysprint.ai.entity.Subject;
import com.studysprint.ai.entity.User;
import com.studysprint.ai.entity.enums.DifficultyLevel;
import com.studysprint.ai.entity.enums.EducationCategory;
import com.studysprint.ai.entity.enums.PreferredStudyTime;
import com.studysprint.ai.entity.enums.PreparationLevel;
import com.studysprint.ai.repository.StudentProfileRepository;
import com.studysprint.ai.repository.SubjectRepository;
import com.studysprint.ai.repository.UserRepository;
import com.studysprint.ai.security.CurrentUserService;
import com.studysprint.ai.util.JsonUtil;
import com.studysprint.ai.util.TimezoneUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
public class StudentProfileService {

    private final StudentProfileRepository profileRepository;
    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final JsonUtil jsonUtil;

    @Transactional(readOnly = true)
    public StudentProfileResponse getProfile() {
        User user = currentUserService.getCurrentUser();
        StudentProfile profile = profileRepository.findByUserId(user.getId()).orElse(null);
        List<Subject> subjects = subjectRepository.findByUserIdAndArchivedFalseOrderByNameAsc(user.getId());
        return mapToResponse(user, profile, subjects);
    }

    @Transactional
    public StudentProfileResponse updateProfile(StudentProfileRequest request) {
        User user = currentUserService.getCurrentUser();

        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
        }
        if (request.timezone() != null && !request.timezone().isBlank()) {
            user.setTimezone(TimezoneUtil.safeZoneId(request.timezone()).getId());
        }
        userRepository.save(user);

        StudentProfile profile = profileRepository.findByUserId(user.getId())
                .orElseGet(() -> StudentProfile.builder().user(user).build());

        profile.setEducationCategory(request.educationCategory());
        profile.setCurrentLevel(clean(request.currentLevel()));
        profile.setInstitutionOrBoard(clean(request.institutionOrBoard()));
        profile.setBranch(clean(request.branch()));
        profile.setYearOrSemester(clean(request.yearOrSemester()));
        profile.setExamName(clean(request.examName()));
        profile.setPreparationLevel(request.preparationLevel());
        profile.setDifficultyPreference(request.difficultyPreference());
        profile.setPreferredStudyTime(request.preferredStudyTime());
        profile.setDailyStudyHours(request.dailyStudyHours());
        profile.setTargetDate(request.targetDate());
        profile.setStudyGoal(clean(request.studyGoal()));
        profile.setAdditionalInstructions(clean(request.additionalInstructions()));
        profile.setAllowUnavailableDays(request.allowUnavailableDays());
        profile = profileRepository.save(profile);

        if (request.subjects() != null) {
            syncSubjects(user, request.subjects());
        }

        List<Subject> subjects = subjectRepository.findByUserIdAndArchivedFalseOrderByNameAsc(user.getId());
        return mapToResponse(user, profile, subjects);
    }

    private void syncSubjects(User user, List<StudentProfileRequest.SubjectInputDto> inputs) {
        List<Subject> existing = subjectRepository.findByUserIdAndArchivedFalseOrderByNameAsc(user.getId());
        Set<String> keepNames = new HashSet<>();

        for (StudentProfileRequest.SubjectInputDto input : inputs) {
            String name = input.name().trim();
            if (name.isEmpty()) continue;
            keepNames.add(name.toLowerCase());

            Subject subject = subjectRepository.findByUserIdAndNameIgnoreCase(user.getId(), name)
                    .orElseGet(() -> Subject.builder().user(user).name(name).build());
            subject.setName(name);
            subject.setArchived(false);
            subject.setColorHex(input.colorHex() != null && !input.colorHex().isBlank() ? input.colorHex().trim() : "#6366F1");
            subject.setDifficulty(input.difficulty() != null ? input.difficulty() : DifficultyLevel.MEDIUM);
            List<String> cleanTopics = input.topics() == null ? List.of() : input.topics().stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .toList();
            subject.setTopicsJson(jsonUtil.toJson(cleanTopics));
            subjectRepository.save(subject);
        }

        for (Subject s : existing) {
            if (!keepNames.contains(s.getName().toLowerCase())) {
                s.setArchived(true);
                subjectRepository.save(s);
            }
        }
    }

    private StudentProfileResponse mapToResponse(User user, StudentProfile profile, List<Subject> subjects) {
        List<StudentProfileResponse.SubjectResponse> subjectDtos = subjects.stream()
                .map(s -> new StudentProfileResponse.SubjectResponse(
                        s.getId(),
                        s.getName(),
                        s.getColorHex(),
                        s.getDifficulty(),
                        jsonUtil.toStringList(s.getTopicsJson())
                ))
                .toList();

        if (profile == null) {
            return new StudentProfileResponse(
                    user.getId(),
                    user.getFullName(),
                    user.getEmail(),
                    user.getTimezone(),
                    EducationCategory.ENGINEERING,
                    null, null, null, null, null,
                    PreparationLevel.BEGINNER,
                    DifficultyLevel.BALANCED,
                    PreferredStudyTime.MORNING,
                    BigDecimal.valueOf(3.0),
                    null, null, null, false,
                    subjectDtos,
                    user.getUpdatedAt()
            );
        }

        return new StudentProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getTimezone(),
                profile.getEducationCategory(),
                profile.getCurrentLevel(),
                profile.getInstitutionOrBoard(),
                profile.getBranch(),
                profile.getYearOrSemester(),
                profile.getExamName(),
                profile.getPreparationLevel(),
                profile.getDifficultyPreference(),
                profile.getPreferredStudyTime(),
                profile.getDailyStudyHours(),
                profile.getTargetDate(),
                profile.getStudyGoal(),
                profile.getAdditionalInstructions(),
                profile.isAllowUnavailableDays(),
                subjectDtos,
                profile.getUpdatedAt()
        );
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
