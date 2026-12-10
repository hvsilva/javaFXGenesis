package assembler;

import assembler.OperandEncoder.EncodedOperand;
import memory.MemoryBus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Assembler68K {

    private final AssemblyParser parser = new AssemblyParser();
    private final OperandEncoder encoder = new OperandEncoder();
    private final InstructionSet instructionSet = new InstructionSet();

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
        String mnemonic = line.mnemonic();
        InstructionEncoder encoder = instructionSet.find(mnemonic);
        if (encoder == null) {
            throw new IllegalArgumentException(
                "Linha " + line.lineNumber() + ": instrução não suportada: " + mnemonic
            );
        }
        return encoder.encode(line, pc, labels, pass1);
    }
    
    private int parseAddressRegister(String regStr, int lineNumber) {
        if (regStr.equalsIgnoreCase("SP")) {
            return 7;
        }
        if (regStr.length() == 2 && (regStr.charAt(0) == 'A' || regStr.charAt(0) == 'a')) {
            int idx = regStr.charAt(1) - '0';
            if (idx >= 0 && idx <= 7) {
                return idx;
            }
        }
        throw new IllegalArgumentException("Linha " + lineNumber + ": LEA exige registrador de endereço destino (A0..A7), recebido: " + regStr);
    }

    // Retorna os 6 bits (MMMrrr) e preenche extWords quando necessário
    private int encodeLeaEffectiveAddress(String eaStr, int lineNumber, List<Integer> extWords) {
        // 1. Endereço absoluto: $0500 ou $000500 (com opcional sufixo .W ou .L)
        String clean = eaStr;
        boolean forceLong = false;
        boolean forceShort = false;

        if (clean.toUpperCase().endsWith(".L")) {
            forceLong = true;
            clean = clean.substring(0, clean.length() - 2).trim();
        } else if (clean.toUpperCase().endsWith(".W")) {
            forceShort = true;
            clean = clean.substring(0, clean.length() - 2).trim();
        }

        if (clean.startsWith("$") || clean.startsWith("0x") || clean.startsWith("0X")) {
            int addr = encoder.parseLiteral(clean, lineNumber); // ajuste conforme assinatura do seu parseLiteral
            if (!forceShort && (forceLong || (addr & 0xFFFF_8000) != 0 && (addr & 0xFFFF_8000) != 0xFFFF_8000)) {
                // Absoluto longo (.L): mode = 111, reg = 001 -> 0b111001 = 0x39
                extWords.add((addr >>> 16) & 0xFFFF);
                extWords.add(addr & 0xFFFF);
                return 0b111_001;
            } else {
                // Absoluto curto (.W): mode = 111, reg = 000 -> 0b111000 = 0x38
                extWords.add(addr & 0xFFFF);
                return 0b111_000;
            }
        }

        // 2. Indireto em registrador: (A0) -> mode = 010, reg = n
        if (clean.startsWith("(") && clean.endsWith(")")) {
            String inner = clean.substring(1, clean.length() - 1).trim();
            int reg = parseAddressRegister(inner, lineNumber);
            return (0b010 << 3) | (reg & 0x7);
        }

        // 3. Deslocamento de 16 bits: d16(A0), ex: 4(A0) ou $0004(A0)
        int openParen = clean.indexOf('(');
        if (openParen > 0 && clean.endsWith(")")) {
            String dispStr = clean.substring(0, openParen).trim();
            String regStr = clean.substring(openParen + 1, clean.length() - 1).trim();
            int disp = encoder.parseLiteral(dispStr, lineNumber);
            int reg = parseAddressRegister(regStr, lineNumber);
            extWords.add(disp & 0xFFFF);
            return (0b101 << 3) | (reg & 0x7);
        }

        throw new IllegalArgumentException("Linha " + lineNumber + ": operando <ea> inválido para LEA: " + eaStr);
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