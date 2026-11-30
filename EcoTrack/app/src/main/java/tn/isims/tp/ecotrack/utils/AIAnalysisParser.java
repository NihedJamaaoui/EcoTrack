package tn.isims.tp.ecotrack.utils;

import org.json.JSONObject;

import tn.isims.tp.ecotrack.models.AIAnalysisResult;

public class AIAnalysisParser {

    public static AIAnalysisResult parse(String json) throws Exception {

        if (json == null || json.trim().isEmpty()) {
            throw new Exception("Réponse IA vide");
        }

        json = json.trim();

        // Nettoyage Markdown
        if (json.startsWith("```json")) {
            json = json.substring(7);
        } else if (json.startsWith("```")) {
            json = json.substring(3);
        }

        if (json.endsWith("```")) {
            json = json.substring(0, json.length() - 3);
        }

        json = json.trim();

        JSONObject object = new JSONObject(json);

        AIAnalysisResult result = new AIAnalysisResult();

        // =====================================
        // STATUT GLOBAL
        // =====================================

        String overallStatus = object.optString(
                "overallStatus", "UNCERTAIN"
        ).toUpperCase();

        if (!isValid(overallStatus,
                "CLEAN", "FLAGGED", "UNCERTAIN")) {

            overallStatus = "UNCERTAIN";
        }

        result.setOverallStatus(overallStatus);

        // =====================================
        // ANALYSE TEXTE
        // =====================================

        result.setTextSafety(
                validValue(
                        object.optString("textSafety", "UNCERTAIN"),
                        "CLEAN", "FLAGGED", "UNCERTAIN",
                        "UNCERTAIN"
                )
        );

        result.setTextClarity(
                validValue(
                        object.optString("textClarity", "VAGUE"),
                        "CLEAR", "VAGUE", "INCOHERENT",
                        "VAGUE"
                )
        );

        result.setTextIssues(
                object.optString("textIssues", "")
        );

        // =====================================
        // ANALYSE IMAGE
        // =====================================

        result.setImageSafety(
                validValue(
                        object.optString("imageSafety", "UNCERTAIN"),
                        "CLEAN", "FLAGGED", "UNCERTAIN",
                        "UNCERTAIN"
                )
        );

        result.setEnvironmentalRelevance(
                validValue(
                        object.optString(
                                "environmentalRelevance",
                                "UNCERTAIN"
                        ),
                        "RELEVANT",
                        "NOT_RELEVANT",
                        "UNCERTAIN",
                        "UNCERTAIN"
                )
        );

        result.setEnvironmentalIssue(
                validValue(
                        object.optString(
                                "environmentalIssue",
                                "NONE"
                        ),
                        "GARBAGE",
                        "POLLUTION",
                        "WASTEWATER",
                        "ENVIRONMENTAL_DAMAGE",
                        "OTHER",
                        "NONE",
                        "NONE"
                )
        );

        // =====================================
        // COHERENCE TEXTE / IMAGE
        // =====================================

        result.setImageTextConsistency(
                validValue(
                        object.optString(
                                "imageTextConsistency",
                                "UNCERTAIN"
                        ),
                        "MATCH",
                        "MISMATCH",
                        "UNCERTAIN",
                        "UNCERTAIN"
                )
        );

        // =====================================
        // RECOMMANDATION
        // =====================================

        String recommendation = object.optString(
                "recommendation", ""
        ).toUpperCase();

        if ("CLEAN".equals(overallStatus)) {
            recommendation = "AUTO_SUBMIT";
        } else if ("FLAGGED".equals(overallStatus)) {
            recommendation = "ASK_FOR_CORRECTION";
        } else {
            recommendation = "HUMAN_REVIEW";
        }

        result.setRecommendation(recommendation);

        // =====================================
        // EXPLICATION
        // =====================================

        result.setExplanation(
                object.optString(
                        "explanation",
                        "Analyse non disponible."
                )
        );

        result.setCorrectionMessage(
                object.optString(
                        "correctionMessage",
                        ""
                )
        );

        // =====================================
        // CONFIANCE
        // =====================================

        result.setConfidence(
                validValue(
                        object.optString(
                                "confidence",
                                "LOW"
                        ),
                        "LOW", "MEDIUM", "HIGH",
                        "LOW"
                )
        );

        return result;
    }

    // Vérifie si une valeur fait partie des valeurs autorisées
    private static boolean isValid(
            String value,
            String... allowedValues
    ) {

        for (String allowed : allowedValues) {
            if (allowed.equalsIgnoreCase(value)) {
                return true;
            }
        }

        return false;
    }

    // Retourne la valeur si elle est autorisée, sinon la valeur par défaut
    private static String validValue(
            String value,
            String... allowedValues
    ) {

        String defaultValue =
                allowedValues[allowedValues.length - 1];

        for (int i = 0; i < allowedValues.length - 1; i++) {

            if (allowedValues[i].equalsIgnoreCase(value)) {
                return allowedValues[i];
            }
        }

        return defaultValue;
    }
}