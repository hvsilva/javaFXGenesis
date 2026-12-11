//NAME
//ADD -- Add Binary
//
//SYNOPSIS
//ADD <ea>,Dn
//
//Size = (Byte, Word, Long)
//
//FUNCTION
//Add the source operand to the destination operand and store
//the result in the destination location. The size of the operation
//may be specified as byte, word, or long.
//
//FORMAT
//-----------------------------------------------------------------
//|15 |14 |13 |12 |11 |10 | 9 | 8 | 7 | 6 | 5 | 4 | 3 | 2 | 1 | 0 |
//|---|---|---|---|-----------|---|---|---|-----------|-----------|
//| 1 | 1 | 0 | 1 | REGISTER  |  OP-MODE  |    MODE   | REGISTER  |
//-----------------***********-------------***********=============
//                  Dn (0..7)    010=.L      source <ea>
//
//REGISTER
//Dn specifies the destination data register (D0..D7).
//Source <ea> specifies the source operand addressing mode and register.
//
//SIZE
//Byte, Word, Long (000=.B, 001=.W, 010=.L for <ea> + Dn -> Dn)
//
//RESULT
//X - Set the same as the carry bit.
//N - Set if the result is negative. Cleared otherwise.
//Z - Set if the result is zero. Cleared otherwise.
//V - Set if an overflow occurs. Cleared otherwise.
//C - Set if a carry is generated. Cleared otherwise.

package instruction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import assembler.InstructionEncoder;
import assembler.OperandSize;
import assembler.OperandUtils;
import assembler.ParsedLine;

public final class ADD implements InstructionEncoder {

    @Override
    public List<Integer> encode(ParsedLine line, int pc, Map<String, Integer> labels, boolean pass1) {
        OperandUtils.requireOperands(line, 2);
        int ln = line.lineNumber();
        OperandSize size = (line.size() != null) ? line.size() : OperandSize.LONG;

        if (size != OperandSize.LONG) {
            throw new IllegalArgumentException(
                    "Linha " + ln + ": tamanho " + size + " ainda não suportado para ADD (use .L)"
            );
        }

        String srcStr = line.operands().get(0).trim();
        String dstStr = line.operands().get(1).trim();

        int dn = OperandUtils.parseDataRegister(dstStr, ln);
        List<Integer> extWords = new ArrayList<>();
        int eaCode = encodeSourceEa(srcStr, ln, labels, pass1, extWords);

        // 1101 rrr 010 mmm rrr -> 0xD080 | (dn << 9) | eaCode
        int opcode = 0xD080 | ((dn & 0x7) << 9) | (eaCode & 0x3F);

        List<Integer> words = new ArrayList<>(1 + extWords.size());
        words.add(opcode);
        words.addAll(extWords);
        return words;
    }

    private int encodeSourceEa(
            String op,
            int ln,
            Map<String, Integer> labels,
            boolean pass1,
            List<Integer> extWords
    ) {
        String upper = op.toUpperCase();

        // Dn -> mode 000
        if (upper.matches("D[0-7]")) {
            int reg = OperandUtils.parseDataRegister(upper, ln);
            return (0b000 << 3) | reg;
        }

        // (An)+ -> mode 011
        if (upper.matches("\\((A[0-7]|SP)\\)\\+")) {
            String regName = upper.substring(1, upper.indexOf(')'));
            int reg = OperandUtils.parseAddressRegister(regName, ln);
            return (0b011 << 3) | reg;
        }

        // -(An) -> mode 100
        if (upper.matches("-\\((A[0-7]|SP)\\)")) {
            String regName = upper.substring(2, upper.indexOf(')'));
            int reg = OperandUtils.parseAddressRegister(regName, ln);
            return (0b100 << 3) | reg;
        }

        // (An) -> mode 010
        if (upper.matches("\\((A[0-7]|SP)\\)")) {
            String regName = upper.substring(1, upper.indexOf(')'));
            int reg = OperandUtils.parseAddressRegister(regName, ln);
            return (0b010 << 3) | reg;
        }

        // #<imm> -> mode 111, reg 100 (32 bits para .L)
        if (op.startsWith("#")) {
            int val = OperandUtils.parseLiteral(op.substring(1).trim(), ln);
            extWords.add((val >>> 16) & 0xFFFF);
            extWords.add(val & 0xFFFF);
            return 0b111_100;
        }

        // Endereço absoluto ($xxxx ou label)
        if (op.startsWith("$") || upper.startsWith("0X") || labels.containsKey(op) || pass1) {
            int addr = (!pass1 && labels.containsKey(op))
                    ? labels.get(op)
                    : (op.startsWith("$") || upper.startsWith("0X") ? OperandUtils.parseLiteral(op, ln) : 0);
            if (addr >= -32768 && addr <= 32767) {
                extWords.add(addr & 0xFFFF);
                return 0b111_000;
            }
            extWords.add((addr >>> 16) & 0xFFFF);
            extWords.add(addr & 0xFFFF);
            return 0b111_001;
        }

        throw new IllegalArgumentException("Linha " + ln + ": operando de origem não suportado em ADD: " + op);
    }
}