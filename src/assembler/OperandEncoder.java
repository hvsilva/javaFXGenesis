package assembler;

import instruction.OperandSize;
import java.util.ArrayList;
import java.util.List;

public class OperandEncoder {

    public record EncodedOperand(int eaBits, List<Integer> extensionWords) {}

    public EncodedOperand encodeEA(String rawOperand, OperandSize size, int lineNumber) {
    	
        String op = rawOperand.trim().toUpperCase();
        List<Integer> ext = new ArrayList<>();

        // 1. Registrador de Dados: D0..D7 -> mode 000, reg 0..7
        if (op.matches("D[0-7]")) {
            int reg = op.charAt(1) - '0';
            return new EncodedOperand((0b000 << 3) | reg, ext);
        }

        // 2. Registrador de Endereço: A0..A7 ou SP -> mode 001, reg 0..7
        if (op.equals("SP")) op = "A7";
        if (op.matches("A[0-7]")) {
            int reg = op.charAt(1) - '0';
            return new EncodedOperand((0b001 << 3) | reg, ext);
        }

        // 3. Indireto com Pós-Incremento: (A0)+ -> mode 011
        if (op.matches("\\((A[0-7]|SP)\\)\\+")) {
            int reg = op.startsWith("(SP") ? 7 : op.charAt(2) - '0';
            return new EncodedOperand((0b011 << 3) | reg, ext);
        }

        // 4. Indireto com Pré-Decremento: -(A0) -> mode 100
        if (op.matches("-\\((A[0-7]|SP)\\)")) {
            int reg = op.startsWith("-(SP") ? 7 : op.charAt(3) - '0';
            return new EncodedOperand((0b100 << 3) | reg, ext);
        }

        // 5. Indireto Simples: (A0) -> mode 010
        if (op.matches("\\((A[0-7]|SP)\\)")) {
            int reg = op.startsWith("(SP") ? 7 : op.charAt(2) - '0';
            return new EncodedOperand((0b010 << 3) | reg, ext);
        }

        // 6. Imediato: #<valor> -> mode 111, reg 100
        if (op.startsWith("#")) {
            int value = parseLiteral(op.substring(1), lineNumber);
            if (size == OperandSize.LONG) {
                ext.add((value >>> 16) & 0xFFFF);
                ext.add(value & 0xFFFF);
            } else {
                ext.add(value & 0xFFFF);
            }
            return new EncodedOperand((0b111 << 3) | 0b100, ext);
        }

        // 7. Endereço Absoluto: $000400 -> mode 111, reg 001 (Long)
        if (op.startsWith("$") || op.matches("\\d+")) {
            int addr = parseLiteral(op, lineNumber);
            ext.add((addr >>> 16) & 0xFFFF);
            ext.add(addr & 0xFFFF);
            return new EncodedOperand((0b111 << 3) | 0b001, ext);
        }

        throw new IllegalArgumentException("Linha " + lineNumber + ": Operando não suportado '" + rawOperand + "'");
    }

    public int parseDataReg(String op, int lineNumber) {
        String clean = op.trim().toUpperCase();
        if (!clean.matches("D[0-7]")) {
            throw new IllegalArgumentException("Linha " + lineNumber + ": Esperado registrador Dn, encontrado '" + op + "'");
        }
        return clean.charAt(1) - '0';
    }

    public int parseAddrReg(String op, int lineNumber) {
        String clean = op.trim().toUpperCase();
        if (clean.equals("SP")) return 7;
        if (!clean.matches("A[0-7]")) {
            throw new IllegalArgumentException("Linha " + lineNumber + ": Esperado registrador An, encontrado '" + op + "'");
        }
        return clean.charAt(1) - '0';
    }

    public int parseLiteral(String text, int lineNumber) {
        String clean = text.trim().toUpperCase();
        try {
            if (clean.startsWith("$"))  return (int) Long.parseLong(clean.substring(1), 16);
            if (clean.startsWith("0X")) return (int) Long.parseLong(clean.substring(2), 16);
            if (clean.startsWith("%"))  return (int) Long.parseLong(clean.substring(1), 2);
            return Integer.parseInt(clean, 10);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Linha " + lineNumber + ": Número inválido '" + text + "'");
        }
    }
}