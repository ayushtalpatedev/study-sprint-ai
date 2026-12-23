package com.studysprint.ai.service;

import com.studysprint.ai.dto.admin.AdminDtos.AdminDashboardResponse;
import com.studysprint.ai.dto.admin.AdminDtos.AdminUserItem;
import com.studysprint.ai.dto.common.PageResponse;
import com.studysprint.ai.entity.User;
import com.studysprint.ai.entity.enums.StudyPlanStatus;
import com.studysprint.ai.entity.enums.TaskStatus;
import com.studysprint.ai.repository.AiGenerationHistoryRepository;
import com.studysprint.ai.repository.StudyPlanRepository;
import com.studysprint.ai.repository.StudyTaskRepository;
import com.studysprint.ai.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final StudyPlanRepository planRepository;
    private final StudyTaskRepository taskRepository;
    private final AiGenerationHistoryRepository aiHistoryRepository;

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboardStats() {
        return new AdminDashboardResponse(
                userRepository.countByDeletedAtIsNull(),
                userRepository.countByDeletedAtIsNullAndEmailVerifiedTrue(),
                userRepository.countByDeletedAtIsNullAndActiveTrue(),
                planRepository.countByStatus(StudyPlanStatus.ACTIVE),
                planRepository.countByStatus(StudyPlanStatus.DRAFT),
                taskRepository.countByStatus(TaskStatus.COMPLETED),
                taskRepository.count(),
                aiHistoryRepository.count()
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserItem> listUsers(Pageable pageable) {
        Page<User> page = userRepository.findByDeletedAtIsNull(pageable);
        List<AdminUserItem> content = page.getContent().stream()
                .map(u -> new AdminUserItem(
                        u.getId(),
                        u.getFullName(),
                        u.getEmail(),
                        u.isEmailVerified(),
                        u.isActive(),
                        u.getTimezone(),
                        u.getRoles().stream().map(r -> r.getName().name()).collect(Collectors.toSet()),
                        u.getCreatedAt()
                ))
                .toList();
        return new PageResponse<>(
                content, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages(), page.isLast()
        );
    }
}
