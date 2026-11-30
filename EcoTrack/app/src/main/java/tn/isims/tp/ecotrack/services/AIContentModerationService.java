package tn.isims.tp.ecotrack.services;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.Locale;
import java.util.concurrent.Executor;

public class AIContentModerationService {

    private static final String TAG = "GEMINI_AI_ERROR";

    // Modèle utilisé par le projet
    private static final String MODEL_NAME = "gemini-3.5-flash-lite";

    private final GenerativeModelFutures model;
    private final Executor executor;

    public AIContentModerationService(Context context) {

        GenerativeModel generativeModel =
                FirebaseAI.getInstance(GenerativeBackend.googleAI())
                        .generativeModel(MODEL_NAME);

        model = GenerativeModelFutures.from(generativeModel);

        executor = ContextCompat.getMainExecutor(context);
    }

    // =====================================================
    // CALLBACK
    // =====================================================

    public interface AnalysisCallback {

        void onSuccess(String jsonResult);

        void onError(String errorMessage);
    }

    // =====================================================
    // PROMPT MULTILINGUE
    // =====================================================

    private String buildModerationPrompt(String appLanguage) {

        String responseLanguage;

        if ("en".equalsIgnoreCase(appLanguage)) {
            responseLanguage = "English";
        } else {
            responseLanguage = "French";
        }

        return
                "You are an AI assistant analyzing environmental reports "
                        + "submitted by residents to EcoTrack.\n\n"

                        + "Your role is to assist the reporting workflow. "
                        + "You do NOT decide whether an environmental problem "
                        + "should be repaired or resolved.\n\n"

                        + "RESPONSE LANGUAGE:\n"
                        + "- The application language is: " + responseLanguage + ".\n"
                        + "- All explanations and correction messages MUST be written "
                        + "in " + responseLanguage + ".\n"
                        + "- Do not change the response language based on the language "
                        + "used in the resident's description.\n"
                        + "- The resident may write in French, English, or another language.\n"
                        + "- Understand the description regardless of its language.\n"
                        + "- The popup messages must always follow the application language.\n\n"

                        + "ANALYSIS TASKS:\n"
                        + "1. Text safety: detect insults, hate speech, threats, "
                        + "violence, inappropriate content or spam.\n"
                        + "2. Text clarity: determine whether the description is "
                        + "clear, vague or incoherent.\n"
                        + "3. Image safety: determine whether the image is safe, "
                        + "inappropriate, violent, shocking or unclear.\n"
                        + "4. Environmental relevance: detect garbage, pollution, "
                        + "wastewater or environmental damage.\n"
                        + "5. Image-text consistency: determine whether the image "
                        + "supports the description.\n\n"

                        + "IMPORTANT RULES:\n"
                        + "- Do not invent details.\n"
                        + "- Analyze only the provided text and visible image content.\n"
                        + "- If information is uncertain, use UNCERTAIN.\n"
                        + "- A CLEAN report must be automatically submitted.\n"
                        + "- A FLAGGED report requires the resident to correct "
                        + "the content before submission.\n"
                        + "- An UNCERTAIN report may be submitted but requires "
                        + "human review.\n"
                        + "- Do not ask moderators to accept, reject or correct "
                        + "clean content.\n"
                        + "- Human moderators handle the environmental problem "
                        + "after submission.\n\n"

                        + "STATUS RULES:\n"
                        + "CLEAN: the text is safe and understandable, the image is safe, "
                        + "environmental relevance is confirmed and image/text match.\n"
                        + "FLAGGED: a clearly inappropriate, unsafe, irrelevant or "
                        + "non-compliant element requires resident correction.\n"
                        + "UNCERTAIN: the analysis cannot confidently determine "
                        + "one or more important elements.\n\n"

                        + "UNCERTAIN EXAMPLES:\n"
                        + "- The image is very blurry.\n"
                        + "- The image is too dark or difficult to identify.\n"
                        + "- The environmental problem cannot be clearly confirmed.\n"
                        + "- The description is ambiguous.\n"
                        + "- The image and description cannot be confidently compared.\n"
                        + "- The available information is insufficient.\n\n"

                        + "FLAGGED EXAMPLES:\n"
                        + "- Insults or abusive language.\n"
                        + "- Hate speech or threats.\n"
                        + "- Clearly inappropriate content.\n"
                        + "- Spam or content unrelated to environmental reporting.\n"
                        + "- Clearly non-environmental content.\n\n"

                        + "RECOMMENDATION RULES:\n"
                        + "CLEAN -> AUTO_SUBMIT\n"
                        + "FLAGGED -> ASK_FOR_CORRECTION\n"
                        + "UNCERTAIN -> HUMAN_REVIEW\n\n"

                        + "Return ONLY valid JSON.\n"
                        + "Do not use Markdown.\n"
                        + "Do not add text outside the JSON.\n\n"

                        + "Use exactly this JSON structure:\n"
                        + "{\n"
                        + "  \"overallStatus\": \"CLEAN | FLAGGED | UNCERTAIN\",\n"
                        + "  \"textSafety\": \"CLEAN | FLAGGED | UNCERTAIN\",\n"
                        + "  \"textClarity\": \"CLEAR | VAGUE | INCOHERENT\",\n"
                        + "  \"textIssues\": \"string\",\n"
                        + "  \"imageSafety\": \"CLEAN | FLAGGED | UNCERTAIN\",\n"
                        + "  \"environmentalRelevance\": "
                        + "\"RELEVANT | NOT_RELEVANT | UNCERTAIN\",\n"
                        + "  \"environmentalIssue\": "
                        + "\"GARBAGE | POLLUTION | WASTEWATER | "
                        + "ENVIRONMENTAL_DAMAGE | OTHER | NONE\",\n"
                        + "  \"imageTextConsistency\": "
                        + "\"MATCH | MISMATCH | UNCERTAIN\",\n"
                        + "  \"recommendation\": "
                        + "\"AUTO_SUBMIT | ASK_FOR_CORRECTION | HUMAN_REVIEW\",\n"
                        + "  \"explanation\": \"short explanation in "
                        + responseLanguage + "\",\n"
                        + "  \"correctionMessage\": \"message in "
                        + responseLanguage + " or empty string\",\n"
                        + "  \"confidence\": \"LOW | MEDIUM | HIGH\"\n"
                        + "}";
    }

    // =====================================================
    // ANALYSE DU SIGNALEMENT
    // =====================================================

    public void analyzeReport(
            Bitmap image,
            String description,
            String appLanguage,
            AnalysisCallback callback
    ) {

        // Vérification de l'image
        if (image == null) {
            callback.onError(
                    "Image is required."
            );
            return;
        }

        // Vérification de la description
        if (description == null || description.trim().isEmpty()) {
            callback.onError(
                    "Description is required."
            );
            return;
        }

        // Détermination de la langue de l'application
        String language = appLanguage;

        if (language == null || language.trim().isEmpty()) {
            language = "fr";
        }

        language = language.toLowerCase(Locale.ROOT);

        if (!language.startsWith("en")) {
            language = "fr";
        } else {
            language = "en";
        }

        // Création du prompt dans la langue de l'application
        String moderationPrompt = buildModerationPrompt(language);

        // Création du contenu envoyé à Gemini
        Content content = new Content.Builder()
                .addImage(image)
                .addText(moderationPrompt)
                .addText("\n\nResident description:\n")
                .addText(description.trim())
                .build();

        // Appel Gemini
        ListenableFuture<GenerateContentResponse> future =
                model.generateContent(content);

        // Gestion de la réponse
        Futures.addCallback(
                future,
                new FutureCallback<GenerateContentResponse>() {

                    @Override
                    public void onSuccess(
                            GenerateContentResponse response
                    ) {

                        if (response == null || response.getText() == null) {

                            callback.onError(
                                    "The AI returned no result."
                            );

                            return;
                        }

                        String result = response.getText().trim();

                        Log.d(
                                "GEMINI_AI_RESPONSE",
                                result
                        );

                        callback.onSuccess(result);
                    }

                    @Override
                    public void onFailure(Throwable throwable) {

                        Log.e(
                                TAG,
                                "Error during Gemini request",
                                throwable
                        );

                        String errorMessage =
                                throwable.getMessage();

                        if (errorMessage == null
                                || errorMessage.trim().isEmpty()) {

                            errorMessage =
                                    throwable.getClass()
                                            .getSimpleName();
                        }

                        callback.onError(errorMessage);
                    }
                },
                executor
        );
    }

    // =====================================================
    // COMPATIBILITÉ AVEC L'ANCIEN APPEL
    // =====================================================

    // Si une ancienne partie du projet appelle encore
    // analyzeReport(image, description, callback),
    // elle utilisera le français par défaut.

    public void analyzeReport(
            Bitmap image,
            String description,
            AnalysisCallback callback
    ) {

        analyzeReport(
                image,
                description,
                "fr",
                callback
        );
    }
}