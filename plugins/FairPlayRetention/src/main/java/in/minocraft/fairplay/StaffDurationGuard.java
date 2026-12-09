package in.minocraft.fairplay;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class StaffDurationGuard {
    enum Result { ALLOW, BLOCK_HELPER_COMMAND, BLOCK_DURATION, BLOCK_PERMANENT }
    private static final long HELPER_LIMIT_SECONDS = 1_800L;
    private static final long MOD_LIMIT_SECONDS = 86_400L;
    private static final Pattern PART = Pattern.compile("(\\d+)([smhd])", Pattern.CASE_INSENSITIVE);

    private StaffDurationGuard() {}

    static Result evaluate(String[] args, boolean helper, boolean mod, boolean admin) {
        if (admin || (!helper && !mod) || args == null || args.length == 0) return Result.ALLOW;
        String command = args[0].toLowerCase(Locale.ROOT);
        if (helper && !mod) {
            if (command.equals("ban") || command.equals("tempban") || command.equals("kick")) return Result.BLOCK_HELPER_COMMAND;
            if (command.equals("mute") || command.equals("tempmute")) {
                Long duration = args.length > 2 ? parseDurationSeconds(args[2]) : null;
                if (duration == null) return Result.BLOCK_PERMANENT;
                return duration <= HELPER_LIMIT_SECONDS ? Result.ALLOW : Result.BLOCK_DURATION;
            }
            return Result.ALLOW;
        }
        if (mod) {
            if (command.equals("ban")) return Result.BLOCK_PERMANENT;
            if (command.equals("mute") || command.equals("tempmute") || command.equals("tempban")) {
                Long duration = args.length > 2 ? parseDurationSeconds(args[2]) : null;
                if (duration == null) return Result.BLOCK_PERMANENT;
                return duration <= MOD_LIMIT_SECONDS ? Result.ALLOW : Result.BLOCK_DURATION;
            }
        }
        return Result.ALLOW;
    }

    static Long parseDurationSeconds(String input) {
        if (input == null || input.isBlank()) return null;
        String value = input.trim().toLowerCase(Locale.ROOT);
        if (value.matches("\\d+")) {
            try {
                long seconds = Long.parseLong(value);
                return seconds > 0 ? seconds : null;
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        Matcher matcher = PART.matcher(value);
        int end = 0;
        long total = 0;
        while (matcher.find()) {
            if (matcher.start() != end) return null;
            long amount;
            try { amount = Long.parseLong(matcher.group(1)); } catch (NumberFormatException ex) { return null; }
            long multiplier = switch (matcher.group(2).toLowerCase(Locale.ROOT)) {
                case "s" -> 1L;
                case "m" -> 60L;
                case "h" -> 3_600L;
                case "d" -> 86_400L;
                default -> 0L;
            };
            try { total = Math.addExact(total, Math.multiplyExact(amount, multiplier)); }
            catch (ArithmeticException ex) { return null; }
            end = matcher.end();
        }
        return end == value.length() && end > 0 && total > 0 ? total : null;
    }
}
