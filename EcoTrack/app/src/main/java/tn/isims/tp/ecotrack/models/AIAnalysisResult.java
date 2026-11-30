package tn.isims.tp.ecotrack.models;

public class AIAnalysisResult {

    // Résultat global de l'analyse
    private String overallStatus;

    // Analyse du texte
    private String textSafety;
    private String textClarity;
    private String textIssues;

    // Analyse de l'image
    private String imageSafety;
    private String environmentalRelevance;
    private String environmentalIssue;

    // Cohérence entre texte et image
    private String imageTextConsistency;

    // Recommandation de l'IA
    private String recommendation;

    // Explication générale
    private String explanation;

    // Message destiné au résident si une correction est nécessaire
    private String correctionMessage;

    // Niveau de confiance
    private String confidence;

    public AIAnalysisResult() {
    }

    public String getOverallStatus() {
        return overallStatus;
    }

    public void setOverallStatus(String overallStatus) {
        this.overallStatus = overallStatus;
    }

    public String getTextSafety() {
        return textSafety;
    }

    public void setTextSafety(String textSafety) {
        this.textSafety = textSafety;
    }

    public String getTextClarity() {
        return textClarity;
    }

    public void setTextClarity(String textClarity) {
        this.textClarity = textClarity;
    }

    public String getTextIssues() {
        return textIssues;
    }

    public void setTextIssues(String textIssues) {
        this.textIssues = textIssues;
    }

    public String getImageSafety() {
        return imageSafety;
    }

    public void setImageSafety(String imageSafety) {
        this.imageSafety = imageSafety;
    }

    public String getEnvironmentalRelevance() {
        return environmentalRelevance;
    }

    public void setEnvironmentalRelevance(String environmentalRelevance) {
        this.environmentalRelevance = environmentalRelevance;
    }

    public String getEnvironmentalIssue() {
        return environmentalIssue;
    }

    public void setEnvironmentalIssue(String environmentalIssue) {
        this.environmentalIssue = environmentalIssue;
    }

    public String getImageTextConsistency() {
        return imageTextConsistency;
    }

    public void setImageTextConsistency(String imageTextConsistency) {
        this.imageTextConsistency = imageTextConsistency;
    }

    public String getRecommendation() {
        return recommendation;
    }

    public void setRecommendation(String recommendation) {
        this.recommendation = recommendation;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }

    public String getCorrectionMessage() {
        return correctionMessage;
    }

    public void setCorrectionMessage(String correctionMessage) {
        this.correctionMessage = correctionMessage;
    }

    public String getConfidence() {
        return confidence;
    }

    public void setConfidence(String confidence) {
        this.confidence = confidence;
    }
}