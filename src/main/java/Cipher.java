import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Scanner;

public class Cipher {

    private static final String ARABIC_ALPHABET = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي";
    private static final int N = ARABIC_ALPHABET.length();

    private static final double[] ARABIC_FREQUENCIES = {
            11.6, // ا
            4.8,  // ب
            3.7,  // ت
            1.1,  // ث
            2.8,  // ج
            2.6,  // ح
            1.1,  // خ
            3.5,  // د
            1.0,  // ذ
            4.7,  // ر
            0.9,  // ز
            6.5,  // س
            3.0,  // ش
            2.9,  // ص
            1.5,  // ض
            1.7,  // ط
            0.7,  // ظ
            3.9,  // ع
            1.0,  // غ
            3.0,  // ف
            2.7,  // ق
            3.6,  // ك
            5.3,  // ل
            3.1,  // م
            7.2,  // ن
            2.5,  // ه
            6.0,  // و
            6.7   // ي
    };

    private static final HttpClient client = HttpClient.newHttpClient();

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.print("Enter your plaintext message: ");
        String plaintext = scanner.nextLine();

        System.out.print("Enter your Caesar cipher key (shift amount): ");
        int key = Integer.parseInt(scanner.nextLine().trim());

        System.out.println("\n--- Step 1: Translating to Arabic using Ollama ---");
        String arabicText = translateToArabic(plaintext);
        System.out.println("Arabic Translation: " + arabicText);

        System.out.println("\n--- Step 2: Encrypting with Caesar Cipher (shift=" + key + ") ---");
        String ciphertext = encrypt(arabicText, key);
        System.out.println("Ciphertext: " + ciphertext);

        System.out.println("\n--- Step 3: Performing Frequency Analysis to Decrypt ---");
        Result best = decrypt(ciphertext);

        System.out.println("\n====================");
        System.out.println("BEST SHIFT: " + best.shift);
        System.out.println("DECRYPTED TEXT: " + best.decrypted);
        System.out.println("ENGLISH TRANSLATION:");
        System.out.println(best.translation);

        scanner.close();
    }

    // ===================== Cipher =====================

    public static String encrypt(String text, int shift) {
        StringBuilder result = new StringBuilder();
        for (char c : text.toCharArray()) {
            int index = ARABIC_ALPHABET.indexOf(c);
            if (index != -1) {
                int newIndex = (index + shift + N) % N;
                result.append(ARABIC_ALPHABET.charAt(newIndex));
            } else {
                result.append(c);
            }
        }
        return result.toString();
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

    // ===================== Freq Analysis =====================

    static class Result {
        int shift;
        String decrypted;
        String translation;
        double score;

        Result(int shift, String decrypted, String translation, double score) {
            this.shift = shift;
            this.decrypted = decrypted;
            this.translation = translation;
            this.score = score;
        }
    }

    public static Result decrypt(String ciphertext) {
        Result best = new Result(0, "", "", Double.MAX_VALUE);

        for (int shift = 0; shift < N; shift++) {
            String decrypted = decryptWithShift(ciphertext, shift);
            double score = scoreByFrequency(decrypted);

            System.out.println("Shift " + shift + " | Score: " + String.format("%.4f", score) + " | " + decrypted);

            if (score < best.score) {
                best = new Result(shift, decrypted, "", score);
            }
        }

        // Only translate the best result
        best.translation = translateToEnglish(best.decrypted);
        return best;
    }

    public static double scoreByFrequency(String text) {
        int[] counts = new int[N];
        int total = 0;

        for (char c : text.toCharArray()) {
            int index = ARABIC_ALPHABET.indexOf(c);
            if (index != -1) {
                counts[index]++;
                total++;
            }
        }

        if (total == 0) return Double.MAX_VALUE;

        double chiSquared = 0;
        for (int i = 0; i < N; i++) {
            double observed = (double) counts[i] / total * 100;
            double expected = ARABIC_FREQUENCIES[i];
            chiSquared += Math.pow(observed - expected, 2) / expected;
        }

        return chiSquared;
    }

    // ===================== Ollama Translation =====================

    public static String translateToArabic(String text) {
        return callOllama("Translate the following English text to Arabic. Reply with only the Arabic translation, no explanation:\n" + text);
    }

    public static String translateToEnglish(String text) {
        return callOllama("Translate the following Arabic text to English. Reply with only the English translation, no explanation:\n" + text);
    }

    public static String callOllama(String prompt) {
        try {
            String safePrompt = prompt.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "");

            String json = "{\"model\":\"llama3.2\",\"prompt\":\"" + safePrompt + "\",\"stream\":false}";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:11434/api/generate"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());

            // Parse "response" field manually without Jackson
            String body = response.body();
            int idx = body.indexOf("\"response\":");
            if (idx != -1) {
                int start = body.indexOf("\"", idx + 11) + 1;
                int end = body.indexOf("\"", start);
                return body.substring(start, end).trim();
            }
            return "NO RESPONSE FIELD";

        } catch (Exception e) {
            e.printStackTrace();
            return "ERROR";
        }
    }
}