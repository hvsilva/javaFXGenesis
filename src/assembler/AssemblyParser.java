package assembler;

import instruction.OperandSize;
import java.util.ArrayList;
import java.util.List;

public class AssemblyParser {

    public ParsedLine parseLine(int lineNumber, String rawLine) {
        // 1. Remove comentários (;)
        int commentIdx = rawLine.indexOf(';');
        String code = (commentIdx >= 0 ? rawLine.substring(0, commentIdx) : rawLine).trim();
        if (code.isEmpty()) {
            return null;
        }

        // 2. Extrai Label opcional (ex: "LOOP:")
        String label = null;
        int colonIdx = code.indexOf(':');
        if (colonIdx > 0 && !code.substring(0, colonIdx).contains(" ")) {
            label = code.substring(0, colonIdx).trim().toUpperCase();
            code = code.substring(colonIdx + 1).trim();
            if (code.isEmpty()) {
                return new ParsedLine(lineNumber, label, null, null, List.of());
            }
        }

        // 3. Separa Mnemônico + Tamanho (ex: "ADD.L") do restante
        String[] parts = code.split("\\s+", 2);
        String rawMnemonic = parts[0].toUpperCase();
        String operandPart = parts.length > 1 ? parts[1].trim() : "";

        OperandSize size = OperandSize.WORD; // Padrão do Motorola 68000 quando omitido
        String mnemonic = rawMnemonic;

        int dotIdx = rawMnemonic.indexOf('.');
        if (dotIdx > 0) {
            mnemonic = rawMnemonic.substring(0, dotIdx);
            String suffix = rawMnemonic.substring(dotIdx + 1);
            size = switch (suffix) {
                case "B", "S" -> OperandSize.BYTE;
                case "W" -> OperandSize.WORD;
                case "L" -> OperandSize.LONG;
                default -> throw new IllegalArgumentException(
                        "Linha " + lineNumber + ": Sufixo de tamanho inválido '." + suffix + "'");
            };
        }

        // 4. Separa operandos respeitando parênteses (ex: "D0, (A1)+")
        List<String> operands = splitOperands(operandPart);
        return new ParsedLine(lineNumber, label, mnemonic, size, operands);
    }

    private List<String> splitOperands(String text) {
        if (text.isEmpty()) return List.of();
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int parenDepth = 0;

        for (char c : text.toCharArray()) {
            if (c == '(') parenDepth++;
            else if (c == ')') parenDepth--;

            if (c == ',' && parenDepth == 0) {
                result.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (!current.isEmpty()) {
            result.add(current.toString().trim());
        }
        return result;
    }
}