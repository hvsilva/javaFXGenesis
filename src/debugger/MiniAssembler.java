package debugger;

import java.util.ArrayList;
import java.util.List;

import assembler.OperandSize;
import memory.MemoryController;

public class MiniAssembler {

    public int assembleAndLoad(String sourceCode, MemoryController memory, int startAddress) {
        List<Integer> words = new ArrayList<>();
        String[] lines = sourceCode.split("\\R");

        for (int i = 0; i < lines.length; i++) {
            int lineNumber = i + 1;
            String line = stripComment(lines[i]).trim();
            if (line.isEmpty()) {
                continue;
            }

            // Separa o mnemônico dos operandos (ex: "MOVEQ" e "#10, D0")
            String[] parts = line.split("\\s+", 2);
            String mnemonic = parts[0].toUpperCase();
            String operandPart = parts.length > 1 ? parts[1].trim() : "";

            switch (mnemonic) {
                case "MOVEQ" -> encodeMoveq(operandPart, words, lineNumber);
                case "ADD.L" -> encodeAluDnToDn(0xD080, "ADD.L", operandPart, words, lineNumber);
                case "SUB.L" -> encodeAluDnToDn(0x9080, "SUB.L", operandPart, words, lineNumber);
                case "STOP"  -> encodeStop(operandPart, words, lineNumber);
                case "NOP"   -> words.add(0x4E71);
                
             // No switch (mnemonic) do MiniAssembler:
                case "MOVE.B"  -> encodeMove(OperandSize.BYTE, operandPart, words, lineNumber);
                case "MOVE.W"  -> encodeMove(OperandSize.WORD, operandPart, words, lineNumber);
                case "MOVE.L", "MOVEA.L" -> encodeMove(OperandSize.LONG, operandPart, words, lineNumber);
                
                
                default -> throw new IllegalArgumentException(
                        "Linha " + lineNumber + ": Instrução não suportada '" + mnemonic + "'"
                );
            }
        }

        int currentAddr = startAddress;
        for (int word : words) {
            memory.writeWord(currentAddr, word);
            currentAddr += 2;
        }
        return words.size();
    }

    private void encodeMoveq(String operands, List<Integer> words, int line) {
        String[] ops = splitOperands(operands, 2, "MOVEQ", line);
        if (!ops[0].startsWith("#")) {
            throw new IllegalArgumentException("Linha " + line + ": MOVEQ exige imediato (#valor).");
        }
        int imm = parseNumber(ops[0].substring(1), line);
        if (imm < -128 || imm > 255) {
            throw new IllegalArgumentException("Linha " + line + ": Valor fora da faixa de 8 bits (-128 a 255).");
        }
        int dstReg = parseDataReg(ops[1], line);
        int opcode = 0x7000 | (dstReg << 9) | (imm & 0xFF);
        words.add(opcode);
    }

    private void encodeAluDnToDn(int baseOpcode, String name, String operands, List<Integer> words, int line) {
        String[] ops = splitOperands(operands, 2, name, line);
        int srcReg = parseDataReg(ops[0], line);
        int dstReg = parseDataReg(ops[1], line);
        int opcode = baseOpcode | (dstReg << 9) | srcReg;
        words.add(opcode);
    }

    private void encodeStop(String operands, List<Integer> words, int line) {
        String[] ops = splitOperands(operands, 1, "STOP", line);
        if (!ops[0].startsWith("#")) {
            throw new IllegalArgumentException("Linha " + line + ": STOP exige imediato (#$2700).");
        }
        int srValue = parseNumber(ops[0].substring(1), line) & 0xFFFF;
        words.add(0x4E72);
        words.add(srValue);
    }

    private String[] splitOperands(String operands, int expectedCount, String mnemonic, int line) {
        if (operands.isEmpty()) {
            throw new IllegalArgumentException("Linha " + line + ": Faltam operandos para " + mnemonic);
        }
        String[] parts = operands.split(",");
        if (parts.length != expectedCount) {
            throw new IllegalArgumentException("Linha " + line + ": " + mnemonic + " espera " + expectedCount + " operando(s).");
        }
        for (int i = 0; i < parts.length; i++) {
            parts[i] = parts[i].trim();
        }
        return parts;
    }

    private int parseDataReg(String token, int line) {
        String upper = token.toUpperCase();
        if (upper.length() == 2 && upper.charAt(0) == 'D' && upper.charAt(1) >= '0' && upper.charAt(1) <= '7') {
            return upper.charAt(1) - '0';
        }
        throw new IllegalArgumentException("Linha " + line + ": Registrador de dados inválido '" + token + "' (use D0-D7).");
    }

    private int parseNumber(String token, int line) {
        try {
            String clean = token.trim();
            if (clean.startsWith("$")) {
                return Integer.parseInt(clean.substring(1), 16);
            }
            if (clean.toLowerCase().startsWith("0x")) {
                return Integer.parseInt(clean.substring(2), 16);
            }
            return Integer.parseInt(clean);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Linha " + line + ": Número inválido '" + token + "'");
        }
    }

    private String stripComment(String line) {
        int idx = line.indexOf(';');
        return idx >= 0 ? line.substring(0, idx) : line;
    }
    
    private void encodeMove(assembler.OperandSize size, String operands, List<Integer> words, int line) {
        String[] ops = splitOperands(operands, 2, "MOVE", line);
        ParsedEa src = parseEffectiveAddress(ops[0], size, line);
        ParsedEa dst = parseEffectiveAddress(ops[1], size, line);

        int sizeBits = switch (size) {
            case BYTE -> 0b01;
            case WORD -> 0b11;
            case LONG -> 0b10;
        };

        // Opcode MOVE: 00 [size:2] [dstReg:3] [dstMode:3] [srcMode:3] [srcReg:3]
        int opcode = (sizeBits << 12)
                | (dst.reg << 9)
                | (dst.mode << 6)
                | (src.mode << 3)
                | src.reg;

        words.add(opcode);
        words.addAll(src.extensionWords);
        words.addAll(dst.extensionWords);
    }

    private ParsedEa parseEffectiveAddress(String token, assembler.OperandSize size, int line) {
        String t = token.trim().toUpperCase();

        // Dn
        if (t.matches("D[0-7]")) {
            return new ParsedEa(0b000, t.charAt(1) - '0', List.of());
        }
        // An
        if (t.matches("A[0-7]")) {
            return new ParsedEa(0b001, t.charAt(1) - '0', List.of());
        }
        // (An)+
        if (t.matches("\\(A[0-7]\\)\\+")) {
            return new ParsedEa(0b011, t.charAt(2) - '0', List.of());
        }
        // -(An)
        if (t.matches("-\\(A[0-7]\\)")) {
            return new ParsedEa(0b100, t.charAt(3) - '0', List.of());
        }
        // (An)
        if (t.matches("\\(A[0-7]\\)")) {
            return new ParsedEa(0b010, t.charAt(2) - '0', List.of());
        }
        // #imediato
        if (t.startsWith("#")) {
            int val = parseNumber(t.substring(1), line);
            List<Integer> ext = (size == assembler.OperandSize.LONG)
                    ? List.of((val >>> 16) & 0xFFFF, val & 0xFFFF)
                    : List.of(val & 0xFFFF);
            return new ParsedEa(0b111, 0b100, ext);
        }
        // Endereço absoluto ($0420)
        if (t.startsWith("$") || t.startsWith("0X")) {
            int addr = parseNumber(t, line);
            return new ParsedEa(0b111, 0b001, List.of((addr >>> 16) & 0xFFFF, addr & 0xFFFF));
        }

        throw new IllegalArgumentException("Linha " + line + ": Modo de endereçamento inválido '" + token + "'");
    }

    private record ParsedEa(int mode, int reg, List<Integer> extensionWords) {}    
    
}