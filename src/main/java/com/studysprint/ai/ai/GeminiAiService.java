package com.studysprint.ai.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studysprint.ai.config.AppProperties;
import com.studysprint.ai.dto.plan.GeneratePlanRequest;
import com.studysprint.ai.entity.*;
import com.studysprint.ai.entity.enums.AiGenerationStatus;
import com.studysprint.ai.entity.enums.AiRequestType;
import com.studysprint.ai.exception.AiGenerationException;
import com.studysprint.ai.repository.AiGenerationHistoryRepository;
import com.studysprint.ai.util.JsonUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class GeminiAiService {

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;
    private final AiOutputValidator outputValidator;
    private final AiGenerationHistoryRepository historyRepository;
    private final ObjectMapper objectMapper;
    private final JsonUtil jsonUtil;
    private final AppProperties appProperties;

    @Value("${spring.ai.google.genai.api-key:}")
    private String geminiApiKey;

    public AiRoadmapSchema generateRoadmap(User user,
                                           GeneratePlanRequest request,
                                           List<WeeklyAvailability> availability,
                                           AiRequestType requestType,
                                           StudyPlan relatedPlan) {
        ChatClient chatClient = requireChatClient();
        int maxAttempts = Math.max(1, appProperties.getAi().getMaxRetries() + 1);
        long startNs = System.nanoTime();
        String feedback = null;
        String lastError = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                String userPrompt = AiPromptTemplates.buildRoadmapUserPrompt(request, availability, feedback);
                String raw = chatClient.prompt()
                        .system(AiPromptTemplates.ROADMAP_SYSTEM_PROMPT)
                        .user(userPrompt)
                        .call()
                        .content();

                String cleanedJson = stripMarkdownFences(raw);
                AiRoadmapSchema parsed = objectMapper.readValue(cleanedJson, AiRoadmapSchema.class);

                List<String> validationErrors = outputValidator.validateRoadmap(
                        parsed, request.startDate(), request.targetDate(), availability, request.allowUnavailableDays()
                );

                if (validationErrors.isEmpty()) {
                    recordHistory(user, relatedPlan, requestType, AiGenerationStatus.SUCCESS, attempt,
                            elapsedMs(startNs), Map.of("goal", request.goal(), "subjects", request.subjects().size()), null);
                    return parsed;
                }

                lastError = String.join("; ", validationErrors);
                feedback = "- " + String.join("\n- ", validationErrors);
                log.warn("AI roadmap validation failed on attempt {}/{}: {}", attempt, maxAttempts, lastError);
            } catch (Exception ex) {
                lastError = ex.getMessage();
                feedback = "Previous output could not be parsed as valid JSON matching the schema: " + ex.getMessage();
                log.warn("AI roadmap generation error on attempt {}/{}: {}", attempt, maxAttempts, ex.getMessage());
            }
        }

        recordHistory(user, relatedPlan, requestType, AiGenerationStatus.VALIDATION_FAILED, maxAttempts,
                elapsedMs(startNs), Map.of("goal", request.goal()), lastError);
        throw new AiGenerationException("AI could not produce a valid study roadmap after " + maxAttempts
                + " attempts. Please adjust your availability or deadline and try again. Details: " + lastError);
    }

    public AiRescheduleSchema generateReschedule(User user,
                                                 StudyPlan plan,
                                                 LocalDate today,
                                                 boolean allowUnavailableDays,
                                                 List<StudyTask> overdueTasks,
                                                 Map<LocalDate, Integer> existingMinutesByDate,
                                                 List<WeeklyAvailability> availability,
                                                 String studentNote) {
        ChatClient chatClient = requireChatClient();
        int maxAttempts = Math.max(1, appProperties.getAi().getMaxRetries() + 1);
        long startNs = System.nanoTime();
        String feedback = null;
        String lastError = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                String userPrompt = AiPromptTemplates.buildRescheduleUserPrompt(
                        plan.getTitle(), today, plan.getTargetDate(), allowUnavailableDays,
                        overdueTasks, existingMinutesByDate, availability, studentNote, feedback
                );
                String raw = chatClient.prompt()
                        .system(AiPromptTemplates.RESCHEDULE_SYSTEM_PROMPT)
                        .user(userPrompt)
                        .call()
                        .content();

                String cleanedJson = stripMarkdownFences(raw);
                AiRescheduleSchema parsed = objectMapper.readValue(cleanedJson, AiRescheduleSchema.class);

                List<String> validationErrors = outputValidator.validateReschedule(
                        parsed, overdueTasks, today, plan.getTargetDate(),
                        existingMinutesByDate, availability, allowUnavailableDays
                );

                if (validationErrors.isEmpty()) {
                    recordHistory(user, plan, AiRequestType.TASK_RESCHEDULE, AiGenerationStatus.SUCCESS, attempt,
                            elapsedMs(startNs), Map.of("overdueCount", overdueTasks.size(), "feasible", parsed.deadlineFeasible()), null);
                    return parsed;
                }

                lastError = String.join("; ", validationErrors);
                feedback = "- " + String.join("\n- ", validationErrors);
                log.warn("AI reschedule validation failed on attempt {}/{}: {}", attempt, maxAttempts, lastError);
            } catch (Exception ex) {
                lastError = ex.getMessage();
                feedback = "Previous output could not be parsed as valid JSON matching the schema: " + ex.getMessage();
                log.warn("AI reschedule generation error on attempt {}/{}: {}", attempt, maxAttempts, ex.getMessage());
            }
        }

        recordHistory(user, plan, AiRequestType.TASK_RESCHEDULE, AiGenerationStatus.VALIDATION_FAILED, maxAttempts,
                elapsedMs(startNs), Map.of("overdueCount", overdueTasks.size()), lastError);
        throw new AiGenerationException("AI could not produce a valid reschedule plan. Details: " + lastError);
    }

    private ChatClient requireChatClient() {
        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
        if (builder == null || geminiApiKey == null || geminiApiKey.isBlank()) {
            throw new AiGenerationException("Google Gemini API key is not configured on the server. Set GEMINI_API_KEY and restart the backend.");
        }
        return builder.build();
    }

    String stripMarkdownFences(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        int startBrace = trimmed.indexOf('{');
        int endBrace = trimmed.lastIndexOf('}');
        if (startBrace >= 0 && endBrace > startBrace) {
            return trimmed.substring(startBrace, endBrace + 1).trim();
        }
        return trimmed.trim();
    }

    private void recordHistory(User user, StudyPlan plan, AiRequestType type, AiGenerationStatus status,
                               int attempts, int latencyMs, Map<String, Object> summary, String errorMessage) {
        try {
            historyRepository.save(AiGenerationHistory.builder()
                    .user(user)
                    .studyPlan(plan)
                    .requestType(type)
                    .status(status)
                    .attemptCount(attempts)
                    .modelName(appProperties.getAi().getModel())
                    .latencyMs(latencyMs)
                    .inputSummaryJson(jsonUtil.toJson(summary))
                    .errorMessage(errorMessage)
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to persist AI generation history: {}", ex.getMessage());
        }
    }

    private int elapsedMs(long startNs) {
        return (int) ((System.nanoTime() - startNs) / 1_000_000L);
    }
}
