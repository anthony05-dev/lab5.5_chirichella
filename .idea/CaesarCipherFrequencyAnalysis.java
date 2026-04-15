import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public class CaesarCipherFrequencyAnalysis {

    private static final String ARABIC_ALPHABET = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي";
    private static final int N = ARABIC_ALPHABET.length();

    private static final HttpClient client = HttpClient.newHttpClient();
    private static final ObjectMapper mapper = new ObjectMapper();

    public static void main(String[] args) {

        String ciphertext = "خضظ كعظغج ششش شسظغظش، ظأنغج شضشظٌ ظغ ظـ \"شضك ظخظ\".";

        Result best = decrypt(ciphertext);

        System.out.println("\n====================");
        System.out.println("BEST SHIFT: " + best.shift);
        System.out.println("ENGLISH:");
        System.out.println(best.translation);
    }

    static class Result {
        int shift;
        String translation;
        double score;

        Result(int shift, String translation, double score) {
            this.shift = shift;
            this.translation = translation;
            this.score = score;
        }
    }

    public static Result decrypt(String ciphertext) {

        Result best = new Result(0, "", -1);

        for (int shift = 0; shift < N; shift++) {

            String decrypted = decryptWithShift(ciphertext, shift);
            String translation = translateWithOllama(decrypted);

            double score = translation.length(); // simple scoring

            System.out.println("Shift " + shift + " → " + translation);

            if (score > best.score) {
                best = new Result(shift, translation, score);
            }
        }

        return best;
    }

    public static String decryptWithShift(String text, int shift) {

        StringBuilder result = new StringBuilder();

        for (char c : text.toCharArray()) {
            int index = ARABIC_ALPHABET.indexOf(c);

            if (index != -1) {
                int newIndex = (index - shift + N) % N;
                result.append(ARABIC_ALPHABET.charAt(newIndex));
            } else {
                result.append(c);
            }
        }

        return result.toString();
    }

    public static String translateWithOllama(String text) {

        try {
            String prompt = """
            Translate this Arabic text into English:

            """ + text;

            String json = """
            {
              "model": "llama3.2",
              "prompt": "%s",
              "stream": false
            }
            """.formatted(prompt.replace("\"", "\\\""));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:11434/api/generate"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());

            JsonNode root = mapper.readTree(response.body());

            return root.get("response").asText();

        } catch (Exception e) {
            return "ERROR";
        }
    }
}