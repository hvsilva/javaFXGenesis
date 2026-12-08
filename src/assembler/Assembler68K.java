package assembler;

import assembler.OperandEncoder.EncodedOperand;
import instruction.OperandSize;
import memory.MemoryBus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Assembler68K {

    private final AssemblyParser parser = new AssemblyParser();
    private final OperandEncoder encoder = new OperandEncoder();

    public record AssemblyResult(int startAddress, int bytesWritten, int instructionCount) {}

    public AssemblyResult assemble(String sourceCode, MemoryBus memory, int startAddress) {
        String[] rawLines = sourceCode.split("\\R");
        List<ParsedLine> lines = new ArrayList<>();
        Map<String, Integer> symbolTable = new HashMap<>();

        // Parse inicial
        for (int i = 0; i < rawLines.length; i++) {
            ParsedLine parsed = parser.parseLine(i + 1, rawLines[i]);
            if (parsed != null) {
                lines.add(parsed);
            }
        }

        // 1ª PASSAGEM: Mapeia labels e calcula o endereço de cada instrução
        int currentAddr = startAddress;
        for (ParsedLine line : lines) {
            if (line.label() != null) {
                symbolTable.put(line.label(), currentAddr);
            }
            if (line.mnemonic() != null) {
                List<Integer> words = encodeInstruction(line, currentAddr, symbolTable, true);
                currentAddr += words.size() * 2;
            }
        }

        // 2ª PASSAGEM: Monta os opcodes definitivos (com labels resolvidas) e grava na Memória
        int writeAddr = startAddress;
        int instructionCount = 0;
        for (ParsedLine line : lines) {
            if (line.mnemonic() == null) continue;
            List<Integer> words = encodeInstruction(line, writeAddr, symbolTable, false);
            for (int word : words) {
                memory.writeWord(writeAddr, word);
                writeAddr += 2;
            }
            instructionCount++;
        }

        return new AssemblyResult(startAddress, writeAddr - startAddress, instructionCount);
    }

    private List<Integer> encodeInstruction(ParsedLine line, int pc, Map<String, Integer> labels, boolean pass1) {
        List<Integer> words = new ArrayList<>();
        String m = line.mnemonic();
        int ln = line.lineNumber();

        switch (m) {
            // 0100 1110 0111 0001 -> $4E71
            case "NOP" -> words.add(0x4E71);

            // 0100 1110 0111 0101 -> $4E75
            case "RTS" -> words.add(0x4E75);

            // 0100 1110 0111 0011 -> $4E73
            case "RTE" -> words.add(0x4E73);

            // 0100 1110 0111 0010 + #<imm16>
            case "STOP" -> {
                requireOperands(line, 1);
                String immStr = line.operands().get(0);
                if (!immStr.startsWith("#")) {
                    throw new IllegalArgumentException("Linha " + ln + ": STOP exige operando imediato (ex: STOP #$2700)");
                }
                int srImm = encoder.parseLiteral(immStr.substring(1), ln) & 0xFFFF;
                words.add(0x4E72);
                words.add(srImm);
            }

            // 0111 RRR 0 IIIIIIII
            case "MOVEQ" -> {
                requireOperands(line, 2);
                String immStr = line.operands().get(0);
                if (!immStr.startsWith("#")) {
                    throw new IllegalArgumentException("Linha " + ln + ": MOVEQ exige imediato #imm8 na origem");
                }
                int imm = encoder.parseLiteral(immStr.substring(1), ln);
                if (imm < -128 || imm > 255) {
                    throw new IllegalArgumentException("Linha " + ln + ": Valor imediato fora da faixa 8-bit (-128..255)");
                }
                int dstReg = encoder.parseDataReg(line.operands().get(1), ln);
                int opcode = (0b0111 << 12) | (dstReg << 9) | (imm & 0xFF);
                words.add(opcode);
            }

            // 00 SS DDD MMM EEE EEE
            case "MOVE" -> {
                requireOperands(line, 2);
                int sizeBits = switch (line.size()) {
                    case BYTE -> 0b01;
                    case WORD -> 0b11;
                    case LONG -> 0b10;
                };
                EncodedOperand src = encoder.encodeEA(line.operands().get(0), line.size(), ln);
                EncodedOperand dst = encoder.encodeEA(line.operands().get(1), line.size(), ln);

                // No MOVE, o destino tem os 3 bits de registrador e 3 bits de modo invertidos: DDD MMM
                int dstMode = (dst.eaBits() >>> 3) & 0x7;
                int dstReg = dst.eaBits() & 0x7;
                int swappedDst = (dstReg << 3) | dstMode;

                int opcode = (sizeBits << 12) | (swappedDst << 6) | src.eaBits();
                words.add(opcode);
                words.addAll(src.extensionWords());
                words.addAll(dst.extensionWords());
            }

            // 00 SS RRR 001 EEE EEE
            case "MOVEA" -> {
                requireOperands(line, 2);
                if (line.size() == OperandSize.BYTE) {
                    throw new IllegalArgumentException("Linha " + ln + ": MOVEA não suporta tamanho .B");
                }
                int sizeBits = (line.size() == OperandSize.WORD) ? 0b11 : 0b10;
                EncodedOperand src = encoder.encodeEA(line.operands().get(0), line.size(), ln);
                int dstReg = encoder.parseAddrReg(line.operands().get(1), ln);
                int opcode = (sizeBits << 12) | (dstReg << 9) | (0b001 << 6) | src.eaBits();
                words.add(opcode);
                words.addAll(src.extensionWords());
            }

            // ADD (1101), SUB (1001), AND (1100), OR (1000)
            case "ADD", "SUB", "AND", "OR" -> {
                requireOperands(line, 2);
                int baseOp = switch (m) {
                    case "ADD" -> 0b1101;
                    case "SUB" -> 0b1001;
                    case "AND" -> 0b1100;
                    case "OR"  -> 0b1000;
                    default -> throw new IllegalStateException();
                };
                encodeAluTwoOp(line, baseOp, words);
            }

            // CMP: 1011 RRR 0 SS EEE EEE
            case "CMP" -> {
                requireOperands(line, 2);
                int sizeBits = encodeSizeBits(line.size());
                EncodedOperand src = encoder.encodeEA(line.operands().get(0), line.size(), ln);
                int dstReg = encoder.parseDataReg(line.operands().get(1), ln);
                int opcode = (0b1011 << 12) | (dstReg << 9) | (sizeBits << 6) | src.eaBits();
                words.add(opcode);
                words.addAll(src.extensionWords());
            }

            // CLR (0100 0010 SS EEE EEE) & TST (0100 1010 SS EEE EEE)
            case "CLR", "TST" -> {
                requireOperands(line, 1);
                int prefix = m.equals("CLR") ? 0b0100_0010 : 0b0100_1010;
                int sizeBits = encodeSizeBits(line.size());
                EncodedOperand dst = encoder.encodeEA(line.operands().get(0), line.size(), ln);
                int opcode = (prefix << 8) | (sizeBits << 6) | dst.eaBits();
                words.add(opcode);
                words.addAll(dst.extensionWords());
            }

            // JMP (0100 1110 11 EEE EEE) & JSR (0100 1110 10 EEE EEE)
            case "JMP", "JSR" -> {
                requireOperands(line, 1);
                int prefix = m.equals("JMP") ? 0b0100_1110_11 : 0b0100_1110_10;
                String target = line.operands().get(0).toUpperCase();
                if (!pass1 && labels.containsKey(target)) {
                    target = String.format("$%06X", labels.get(target));
                } else if (pass1 && !target.startsWith("$") && !target.startsWith("(")) {
                    target = "$000000";
                }
                EncodedOperand dst = encoder.encodeEA(target, OperandSize.LONG, ln);
                words.add((prefix << 6) | dst.eaBits());
                words.addAll(dst.extensionWords());
            }

            // Desvios relativos: BRA (0000), BSR (0001), BNE (0110), BEQ (0111)
            case "BRA", "BSR", "BNE", "BEQ" -> {
                requireOperands(line, 1);
                int cond = switch (m) {
                    case "BRA" -> 0b0000;
                    case "BSR" -> 0b0001;
                    case "BNE" -> 0b0110;
                    case "BEQ" -> 0b0111;
                    default -> throw new IllegalStateException();
                };
                String target = line.operands().get(0).toUpperCase();
                int disp = 0;
                if (!pass1) {
                    int targetAddr = labels.containsKey(target)
                            ? labels.get(target)
                            : encoder.parseLiteral(target, ln);
                    disp = targetAddr - (pc + 2);
                    if (disp < -128 || disp > 127 || disp == 0) {
                        throw new IllegalArgumentException("Linha " + ln + ": Deslocamento curto fora da faixa (-128..+127)");
                    }
                }
                words.add((0b0110 << 12) | (cond << 8) | (disp & 0xFF));
            }

            default -> throw new IllegalArgumentException("Linha " + ln + ": Instrução desconhecida '" + m + "'");
        }
        return words;
    }

    private void encodeAluTwoOp(ParsedLine line, int baseOp, List<Integer> words) {
        int ln = line.lineNumber();
        int sizeBits = encodeSizeBits(line.size());
        String op0 = line.operands().get(0).toUpperCase();
        String op1 = line.operands().get(1).toUpperCase();

        if (op1.matches("D[0-7]")) {
            // Direção 0: <ea> op Dn -> Dn
            int regDn = encoder.parseDataReg(op1, ln);
            EncodedOperand src = encoder.encodeEA(op0, line.size(), ln);
            words.add((baseOp << 12) | (regDn << 9) | (0 << 8) | (sizeBits << 6) | src.eaBits());
            words.addAll(src.extensionWords());
        } else if (op0.matches("D[0-7]")) {
            // Direção 1: Dn op <ea> -> <ea>
            int regDn = encoder.parseDataReg(op0, ln);
            EncodedOperand dst = encoder.encodeEA(op1, line.size(), ln);
            words.add((baseOp << 12) | (regDn << 9) | (1 << 8) | (sizeBits << 6) | dst.eaBits());
            words.addAll(dst.extensionWords());
        } else {
            throw new IllegalArgumentException("Linha " + ln + ": Pelo menos um operando deve ser Dn em " + line.mnemonic());
        }
    }

    private int encodeSizeBits(OperandSize size) {
        return switch (size) {
            case BYTE -> 0b00;
            case WORD -> 0b01;
            case LONG -> 0b10;
        };
    }

    private void requireOperands(ParsedLine line, int expected) {
        if (line.operands().size() != expected) {
            throw new IllegalArgumentException(
                    "Linha " + line.lineNumber() + ": " + line.mnemonic() + " espera " + expected + " operando(s).");
        }
    }
}