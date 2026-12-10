package com.irremotelab.app.infrared;

import com.irremotelab.app.data.entity.InfraredCode;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java duplicate detection used by the repository and unit tests.
 */
public final class CodeDeduplicator {
    private CodeDeduplicator() {
    }

    public static boolean isDuplicate(InfraredCode candidate, List<InfraredCode> existing,
                                      long ignoreId) {
        if (candidate == null || existing == null) {
            return false;
        }
        String candidateHex = normalizeHex(candidate.hexData);
        for (InfraredCode item : existing) {
            if (item == null || item.id == ignoreId) {
                continue;
            }
            if (!candidateHex.isEmpty() && candidate.frequency == item.frequency
                    && normalize(candidate.protocol).equals(normalize(item.protocol))
                    && candidateHex.equals(normalizeHex(item.hexData))) {
                return true;
            }
            if (candidate.frequency == item.frequency
                    && candidate.rawPattern != null && candidate.rawPattern.length > 0
                    && Arrays.equals(candidate.rawPattern, item.rawPattern)) {
                return true;
            }
        }
        return false;
    }

    public static String normalizeHex(String hex) {
        if (hex == null) {
            return "";
        }
        return hex.replaceAll("[\\s,;:]", "").toUpperCase(Locale.US);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.US);
    }
}
