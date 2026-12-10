package assembler;

public final class OperandUtils {

    private OperandUtils() {}

    public static void requireOperands(ParsedLine line, int expectedCount) {
        int actual = (line.operands() == null) ? 0 : line.operands().size();
        if (actual != expectedCount) {
            throw new IllegalArgumentException(
                "Linha " + line.lineNumber() + ": " + line.mnemonic() +
                " exige " + expectedCount + " operando(s), recebido(s): " + actual
            );
        }
    }

    public static int parseAddressRegister(String regStr, int lineNumber) {
        String s = regStr.trim().toUpperCase();
        if ("SP".equals(s)) {
            return 7;
        }
        if (s.length() == 2 && s.charAt(0) == 'A') {
            int idx = s.charAt(1) - '0';
            if (idx >= 0 && idx <= 7) {
                return idx;
            }
        }
        throw new IllegalArgumentException(
            "Linha " + lineNumber + ": registrador de endereço inválido (esperado A0..A7 ou SP): " + regStr
        );
    }

    public static int parseDataRegister(String regStr, int lineNumber) {
        String s = regStr.trim().toUpperCase();
        if (s.length() == 2 && s.charAt(0) == 'D') {
            int idx = s.charAt(1) - '0';
            if (idx >= 0 && idx <= 7) {
                return idx;
            }
        }
        throw new IllegalArgumentException(
            "Linha " + lineNumber + ": registrador de dados inválido (esperado D0..D7): " + regStr
        );
    }

    public static int parseLiteral(String token, int lineNumber) {
        String s = token.trim();
        try {
            if (s.startsWith("$")) {
                return (int) Long.parseLong(s.substring(1), 16);
            }
            if (s.startsWith("0x") || s.startsWith("0X")) {
                return (int) Long.parseLong(s.substring(2), 16);
            }
            if (s.startsWith("%")) {
                return (int) Long.parseLong(s.substring(1), 2);
            }
            return Integer.parseInt(s);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(
                "Linha " + lineNumber + ": literal inválido: " + token, ex
            );
        }
    }
}