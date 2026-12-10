//NAME
//MOVE -- Source -> Destination
//
//SYNOPSIS
//MOVE <ea>,<ea>
//
//Size = (Byte, Word, Long)
//
//FUNCTION
//Move the content of the source to the destination location.
//The data is examined as it is moved, and the condition codes
//set accordingly.
//
//FORMAT
//-----------------------------------------------------------------
//|15 |14 |13 |12 |11 |10 | 9 | 8 | 7 | 6 | 5 | 4 | 3 | 2 | 1 | 0 |
//|---|---|-------|-----------|-----------|-----------|-----------|
//| 0 | 0 |  SIZE |  REGISTER |    MODE   |    MODE   | REGISTER  |
//----------------************************=========================
//                    destination <ea>           source <ea>
//
//REGISTER
//Destination <ea> specifies destination operand, addressing modes
//allowed are:
//--------------------------------- -------------------------------
//|Addressing Mode|Mode| Register | |Addressing Mode|Mode|Register|
//|-------------------------------| |-----------------------------|
//|      Dn       |000 |N° reg. Dn| |    Abs.W      |111 |  000   |
//|-------------------------------| |-----------------------------|
//|      An       | -  |     -    | |    Abs.L      |111 |  001   |
//|-------------------------------| |-----------------------------|
//|     (An)      |010 |N° reg. An| |   (d16,PC)    | -  |   -    |
//|-------------------------------| |-----------------------------|
//|     (An)+     |011 |N° reg. An| |   (d8,PC,Xi)  | -  |   -    |
//|-------------------------------| |-----------------------------|
//|    -(An)      |100 |N° reg. An| |   (bd,PC,Xi)  | -  |   -    |
//|-------------------------------| |-----------------------------|
//|    (d16,An)   |101 |N° reg. An| |([bd,PC,Xi],od)| -  |   -    |
//|-------------------------------| |-----------------------------|
//|   (d8,An,Xi)  |110 |N° reg. An| |([bd,PC],Xi,od)| -  |   -    |
//|-------------------------------| |-----------------------------|
//|   (bd,An,Xi)  |110 |N° reg. An| |    #data      | -  |   -    |
//|-------------------------------| -------------------------------
//|([bd,An,Xi]od) |110 |N° reg. An|
//|-------------------------------|
//|([bd,An],Xi,od)|110 |N° reg. An|
//---------------------------------
//
//Source <ea> specifies source operand, addressing modes allowed are:
//--------------------------------- -------------------------------
//|Addressing Mode|Mode| Register | |Addressing Mode|Mode|Register|
//|-------------------------------| |-----------------------------|
//|      Dn       |000 |N° reg. Dn| |    Abs.W      |111 |  000   |
//|-------------------------------| |-----------------------------|
//|      An *     |001 |N° reg. An| |    Abs.L      |111 |  001   |
//|-------------------------------| |-----------------------------|
//|     (An)      |010 |N° reg. An| |   (d16,PC)    |111 |  010   |
//|-------------------------------| |-----------------------------|
//|     (An)+     |011 |N° reg. An| |   (d8,PC,Xi)  |111 |  011   |
//|-------------------------------| |-----------------------------|
//|    -(An)      |100 |N° reg. An| |   (bd,PC,Xi)  |111 |  011   |
//|-------------------------------| |-----------------------------|
//|    (d16,An)   |101 |N° reg. An| |([bd,PC,Xi],od)|111 |  011   |
//|-------------------------------| |-----------------------------|
//|   (d8,An,Xi)  |110 |N° reg. An| |([bd,PC],Xi,od)|111 |  011   |
//|-------------------------------| |-----------------------------|
//|   (bd,An,Xi)  |110 |N° reg. An| |    #data      |111 |  100   |
//|-------------------------------| -------------------------------
//|([bd,An,Xi]od) |110 |N° reg. An|
//|-------------------------------|
//|([bd,An],Xi,od)|110 |N° reg. An|
//---------------------------------
// * Word or Long only.
//
//SIZE
//01->Byte
//11->Word
//10->Long
//
//RESULT
//X - Not affected.
//N - Set if the result is negative. Cleared otherwise.
//Z - Set if the result is zero. Cleared otherwise.
//V - Always cleared.
//C - Always cleared.

package instruction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import assembler.InstructionEncoder;
import assembler.OperandSize;
import assembler.OperandUtils;
import assembler.ParsedLine;

public final class MOVE implements InstructionEncoder {

    @Override
    public List<Integer> encode(ParsedLine line, int pc, Map<String, Integer> labels, boolean pass1) {
        OperandUtils.requireOperands(line, 2);
        int ln = line.lineNumber();
        OperandSize size = (line.size() != null) ? line.size() : OperandSize.LONG;

        int sizeBits = switch (size) {
            case BYTE -> 0b01;
            case WORD -> 0b11;
            case LONG -> 0b10;
        };

        String srcStr = line.operands().get(0).trim();
        String dstStr = line.operands().get(1).trim();

        List<Integer> srcExt = new ArrayList<>();
        int srcEa = encodeOperand(srcStr, size, ln, labels, pass1, srcExt);

        List<Integer> dstExt = new ArrayList<>();
        int dstEa = encodeOperand(dstStr, size, ln, labels, pass1, dstExt);

        int srcMode = (srcEa >>> 3) & 0x7;
        int srcReg  = srcEa & 0x7;

        int dstMode = (dstEa >>> 3) & 0x7;
        int dstReg  = dstEa & 0x7;

        int opcode = ((sizeBits & 0x3) << 12)
                | ((dstReg & 0x7) << 9)
                | ((dstMode & 0x7) << 6)
                | ((srcMode & 0x7) << 3)
                | (srcReg & 0x7);

        List<Integer> words = new ArrayList<>(1 + srcExt.size() + dstExt.size());
        words.add(opcode);
        words.addAll(srcExt);
        words.addAll(dstExt);
        return words;
    }

    private int encodeOperand(
            String op,
            OperandSize size,
            int ln,
            Map<String, Integer> labels,
            boolean pass1,
            List<Integer> extWords
    ) {
        String upper = op.toUpperCase();

        if (upper.matches("D[0-7]")) {
            int reg = OperandUtils.parseDataRegister(upper, ln);
            return (0b000 << 3) | reg;
        }

        if (upper.matches("A[0-7]") || "SP".equals(upper)) {
            if (size == OperandSize.BYTE) {
                throw new IllegalArgumentException(
                        "Linha " + ln + ": acesso BYTE não permitido em registrador de endereço: " + op
                );
            }
            int reg = OperandUtils.parseAddressRegister(upper, ln);
            return (0b001 << 3) | reg;
        }

        if (op.startsWith("#")) {
            int val = OperandUtils.parseLiteral(op.substring(1).trim(), ln);
            if (size == OperandSize.LONG) {
                extWords.add((val >>> 16) & 0xFFFF);
                extWords.add(val & 0xFFFF);
            } else {
                extWords.add(val & 0xFFFF);
            }
            return 0b111_100;
        }

        if (upper.matches("\\((A[0-7]|SP)\\)\\+")) {
            String regName = upper.substring(1, upper.indexOf(')'));
            int reg = OperandUtils.parseAddressRegister(regName, ln);
            return (0b011 << 3) | reg;
        }

        if (upper.matches("-\\((A[0-7]|SP)\\)")) {
            String regName = upper.substring(2, upper.indexOf(')'));
            int reg = OperandUtils.parseAddressRegister(regName, ln);
            return (0b100 << 3) | reg;
        }

        if (upper.matches("\\((A[0-7]|SP)\\)")) {
            String regName = upper.substring(1, upper.indexOf(')'));
            int reg = OperandUtils.parseAddressRegister(regName, ln);
            return (0b010 << 3) | reg;
        }

        if (op.startsWith("$") || upper.startsWith("0X") || labels.containsKey(op) || pass1) {
            int addr = (!pass1 && labels.containsKey(op))
                    ? labels.get(op)
                    : (op.startsWith("$") || upper.startsWith("0X") ? OperandUtils.parseLiteral(op, ln) : 0);
            boolean shortAddr = (addr >= -32768 && addr <= 32767) || (addr >= 0 && addr <= 0x7FFF);
            if (shortAddr) {
                extWords.add(addr & 0xFFFF);
                return 0b111_000;
            } else {
                extWords.add((addr >>> 16) & 0xFFFF);
                extWords.add(addr & 0xFFFF);
                return 0b111_001;
            }
        }

        throw new IllegalArgumentException("Linha " + ln + ": operando não suportado em MOVE: " + op);
    }
}