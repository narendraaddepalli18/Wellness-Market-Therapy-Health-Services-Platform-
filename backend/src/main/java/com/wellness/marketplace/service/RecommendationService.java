package com.wellness.marketplace.service;

import com.wellness.marketplace.model.Recommendation;
import com.wellness.marketplace.repository.RecommendationRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class RecommendationService {

    private static final Logger logger =
            LoggerFactory.getLogger(RecommendationService.class);

    @Autowired
    private RecommendationRepository recommendationRepository;

    @Autowired
    private ExternalAPIService externalAPIService;

    @Autowired
    private AnalyticsService analyticsService;

    @Autowired
    private NotificationService notificationService;

    private final Map<String, String> symptomTherapyMap =
            new HashMap<String, String>();

    public RecommendationService() {

        symptomTherapyMap.put("back pain", "Chiropractic");
        symptomTherapyMap.put("stress", "Acupuncture");
        symptomTherapyMap.put("anxiety", "Ayurveda");
        symptomTherapyMap.put("muscle pain", "Physiotherapy");
        symptomTherapyMap.put("headache", "Acupuncture");
        symptomTherapyMap.put("joint pain", "Physiotherapy");
        symptomTherapyMap.put("insomnia", "Ayurveda");
        symptomTherapyMap.put("digestive issues", "Ayurveda");
        symptomTherapyMap.put("hypertension", "Yoga Therapy");
        symptomTherapyMap.put("diabetes", "Nutritional Therapy");
        symptomTherapyMap.put("obesity", "Fitness & Wellness");
        symptomTherapyMap.put("sleep disorder", "Ayurveda");
        symptomTherapyMap.put("migraine", "Naturopathy");
        symptomTherapyMap.put("arthritis", "Physiotherapy");
    }

    /**
     * Generate recommendation for a user.
     */
    public Recommendation generateRecommendation(
            Long userId,
            String symptom) {

        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }

        if (symptom == null || symptom.trim().isEmpty()) {
            throw new IllegalArgumentException("Symptom cannot be empty");
        }

        String cleanedSymptom = symptom.trim();

        String normalizedSymptom =
                cleanedSymptom.toLowerCase();

        try {

            String suggestedTherapy =
                    symptomTherapyMap.getOrDefault(
                            normalizedSymptom,
                            "General Wellness Consultation"
                    );

            Recommendation recommendation =
                    new Recommendation();

            recommendation.setUserId(userId);
            recommendation.setSymptom(cleanedSymptom);
            recommendation.setSuggestedTherapy(suggestedTherapy);
            recommendation.setSourceAPI("AI_ENGINE");
            recommendation.setTimestamp(LocalDateTime.now());

            enrichRecommendationWithExternalData(
                    recommendation,
                    cleanedSymptom
            );

            Recommendation savedRecommendation =
                    recommendationRepository.save(recommendation);

            logSuccessfulAnalytics(
                    userId,
                    cleanedSymptom,
                    suggestedTherapy,
                    savedRecommendation
            );

            sendRecommendationNotification(
                    userId,
                    cleanedSymptom,
                    suggestedTherapy
            );

            logger.info(
                    "Recommendation generated successfully for user {}",
                    userId
            );

            return savedRecommendation;

        } catch (Exception e) {

            logger.error(
                    "Error generating recommendation for user {}",
                    userId,
                    e
            );

            logFailedAnalytics(
                    userId,
                    cleanedSymptom,
                    e
            );

            throw new RuntimeException(
                    "Failed to generate recommendation",
                    e
            );
        }
    }

    /**
     * Enrich recommendation using external APIs.
     */
    private void enrichRecommendationWithExternalData(
            Recommendation recommendation,
            String symptom) {

        int successCount = 0;

        StringBuilder description =
                new StringBuilder();

        description
                .append("Symptom: ")
                .append(symptom)
                .append("\n");

        description
                .append("Suggested Therapy: ")
                .append(recommendation.getSuggestedTherapy())
                .append("\n\n");

        /*
         * FDA medication information
         */
        try {

            String medicationData =
                    externalAPIService.fetchMedicationInfo(symptom);

            if (isValidResponse(medicationData)) {

                recommendation.setFdaDrugInfo(
                        medicationData
                );

                description
                        .append("FDA Drug Information: ")
                        .append(medicationData)
                        .append("\n\n");

                successCount++;

                logger.info(
                        "FDA information retrieved successfully"
                );
            }

        } catch (Exception e) {

            logger.warn(
                    "Failed to fetch FDA medication information",
                    e
            );
        }

        /*
         * WHO guidelines
         */
        try {

            String whoGuidelines =
                    externalAPIService.fetchWHOGuidelines(symptom);

            if (isValidResponse(whoGuidelines)) {

                recommendation.setWhoGuidelines(
                        whoGuidelines
                );

                description
                        .append("WHO Guidelines: ")
                        .append(whoGuidelines)
                        .append("\n\n");

                successCount++;

                logger.info(
                        "WHO guidelines retrieved successfully"
                );
            }

        } catch (Exception e) {

            logger.warn(
                    "Failed to fetch WHO guidelines",
                    e
            );
        }

        /*
         * Fitness information
         */
        try {

            String fitnessData =
                    externalAPIService.fetchFitnessData(
                            recommendation.getSuggestedTherapy()
                    );

            if (isValidResponse(fitnessData)) {

                recommendation.setFitnessData(
                        fitnessData
                );

                description
                        .append("Fitness Data: ")
                        .append(fitnessData)
                        .append("\n\n");

                successCount++;

                logger.info(
                        "Fitness data retrieved successfully"
                );
            }

        } catch (Exception e) {

            logger.warn(
                    "Failed to fetch fitness data",
                    e
            );
        }

        recommendation.setEnrichedDescription(
                description.toString()
        );

        recommendation.setConfidenceLevel(
                calculateConfidenceLevel(successCount)
        );

        logger.info(
                "Recommendation enriched using {} external sources",
                successCount
        );
    }

    /**
     * Validate external API response.
     */
    private boolean isValidResponse(String response) {

        if (response == null ||
                response.trim().isEmpty()) {

            return false;
        }

        String lowerCaseResponse =
                response.toLowerCase();

        if (lowerCaseResponse.contains("error")) {
            return false;
        }

        if (lowerCaseResponse.contains("no medication")) {
            return false;
        }

        if (lowerCaseResponse.contains("no fitness")) {
            return false;
        }

        return true;
    }

    /**
     * Calculate confidence level.
     */
    private String calculateConfidenceLevel(
            int successCount) {

        if (successCount == 3) {
            return "HIGH";
        }

        if (successCount == 2) {
            return "MEDIUM";
        }

        return "LOW";
    }

    /**
     * Log successful analytics.
     */
    private void logSuccessfulAnalytics(
            Long userId,
            String symptom,
            String suggestedTherapy,
            Recommendation recommendation) {

        try {

            analyticsService.logAction(
                    userId,
                    "RECOMMENDATION_GENERATED",
                    "RECOMMENDATIONS",
                    "Symptom: " + symptom
                            + ", Therapy: "
                            + suggestedTherapy,
                    "AI_ENGINE",
                    "Recommendation",
                    recommendation.getId(),
                    "SUCCESS",
                    null
            );

        } catch (Exception e) {

            logger.warn(
                    "Failed to log recommendation analytics",
                    e
            );
        }
    }

    /**
     * Send recommendation notification.
     */
    private void sendRecommendationNotification(
            Long userId,
            String symptom,
            String suggestedTherapy) {

        try {

            notificationService.sendNotification(
                    userId,
                    "New Health Recommendation",
                    "We have a personalized recommendation for: "
                            + symptom
                            + ". Suggested: "
                            + suggestedTherapy
            );

        } catch (Exception e) {

            logger.warn(
                    "Failed to send recommendation notification",
                    e
            );
        }
    }

    /**
     * Log failed recommendation generation.
     */
    private void logFailedAnalytics(
            Long userId,
            String symptom,
            Exception exception) {

        try {

            analyticsService.logAction(
                    userId,
                    "RECOMMENDATION_GENERATION_FAILED",
                    "RECOMMENDATIONS",
                    "Symptom: " + symptom,
                    "AI_ENGINE",
                    null,
                    null,
                    "FAILURE",
                    exception.getMessage()
            );

        } catch (Exception e) {

            logger.warn(
                    "Failed to log failed recommendation analytics",
                    e
            );
        }
    }

    /**
     * Get all recommendations for a user.
     */
    public List<Recommendation> getUserRecommendations(
            Long userId) {

        if (userId == null) {
            throw new IllegalArgumentException(
                    "User ID cannot be null"
            );
        }

        return recommendationRepository.findByUserId(
                userId
        );
    }

    /**
     * Get recommendations by therapy type.
     */
    public List<Recommendation> getRecommendationsByTherapy(
            String therapy) {

        if (therapy == null ||
                therapy.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Therapy cannot be empty"
            );
        }

        return recommendationRepository
                .findBySuggestedTherapy(
                        therapy.trim()
                );
    }
}