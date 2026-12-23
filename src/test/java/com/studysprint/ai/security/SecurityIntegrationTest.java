package com.studysprint.ai.security;

import com.studysprint.ai.entity.Role;
import com.studysprint.ai.entity.StudyPlan;
import com.studysprint.ai.entity.User;
import com.studysprint.ai.entity.enums.EducationCategory;
import com.studysprint.ai.entity.enums.RoleName;
import com.studysprint.ai.entity.enums.StudyPlanStatus;
import com.studysprint.ai.repository.RoleRepository;
import com.studysprint.ai.repository.StudyPlanRepository;
import com.studysprint.ai.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private StudyPlanRepository studyPlanRepository;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    @Test
    void unauthenticatedCannotAccessProtectedEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/study-plans"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidJwtCannotAccessProtectedEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/study-plans")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotAccessAdminDashboard() throws Exception {
        Role studentRole = roleRepository.findByName(RoleName.ROLE_STUDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().name(RoleName.ROLE_STUDENT).build()));
        User student = userRepository.save(User.builder()
                .fullName("Student Role Test")
                .email("student-role@test.com")
                .passwordHash("hashed")
                .emailVerified(true)
                .active(true)
                .roles(Set.of(studentRole))
                .build());
        String jwt = jwtTokenProvider.generateToken(new UserPrincipal(student));

        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentACannotAccessStudentBStudyPlan() throws Exception {
        Role studentRole = roleRepository.findByName(RoleName.ROLE_STUDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().name(RoleName.ROLE_STUDENT).build()));
        User studentA = userRepository.save(User.builder()
                .fullName("Student A")
                .email("student-a@test.com")
                .passwordHash("hashed")
                .emailVerified(true)
                .active(true)
                .roles(Set.of(studentRole))
                .build());
        User studentB = userRepository.save(User.builder()
                .fullName("Student B")
                .email("student-b@test.com")
                .passwordHash("hashed")
                .emailVerified(true)
                .active(true)
                .roles(Set.of(studentRole))
                .build());

        StudyPlan planB = studyPlanRepository.save(StudyPlan.builder()
                .user(studentB)
                .title("Private Plan B")
                .goal("Ace GATE")
                .educationCategory(EducationCategory.COMPETITIVE_EXAM)
                .startDate(LocalDate.now())
                .targetDate(LocalDate.now().plusDays(30))
                .totalWeeks(5)
                .status(StudyPlanStatus.DRAFT)
                .build());

        String jwtA = jwtTokenProvider.generateToken(new UserPrincipal(studentA));

        mockMvc.perform(get("/api/v1/study-plans/" + planB.getId())
                        .header("Authorization", "Bearer " + jwtA))
                .andExpect(status().isNotFound());
    }
}
