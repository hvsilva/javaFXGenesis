package instruction;

import java.util.List;
import java.util.Map;

import assembler.InstructionEncoder;
import assembler.OperandUtils;
import assembler.ParsedLine;

//NAME
//MOVEQ -- Move Quick
//
//SYNOPSIS
//MOVEQ #<data>,Dn
//
//Size = Long (sign-extended from 8-bit immediate data)
//
//FUNCTION
//Move a byte of immediate data into a 32-bit data register.
//The 8-bit immediate value is sign-extended to 32 bits, and
//the condition codes are set according to the 32-bit result.
//
//FORMAT
//-----------------------------------------------------------------
//|15 |14 |13 |12 |11 |10 | 9 | 8 | 7 | 6 | 5 | 4 | 3 | 2 | 1 | 0 |
//|---|---|---|---|-----------|---|-------------------------------|
//| 0 | 1 | 1 | 1 | REGISTER  | 0 |             DATA              |
//-----------------***********-----===============================
//                Dn (0..7)         8-bit signed immediate (-128..127)
//
//REGISTER
//Dn specifies the destination data register (D0..D7).
//DATA specifies an 8-bit immediate value encoded directly in bits 7..0.
//
//SIZE
//Long (8-bit immediate sign-extended to 32 bits)
//
//RESULT
//X - Not affected.
//N - Set if the result is negative. Cleared otherwise.
//Z - Set if the result is zero. Cleared otherwise.
//V - Always cleared.
//C - Always cleared.
public final class MOVEQ implements InstructionEncoder {
    @Override
    public List<Integer> encode(ParsedLine line, int pc, Map<String, Integer> labels, boolean pass1) {
        OperandUtils.requireOperands(line, 2);
        String immStr = line.operands().get(0).trim();
        String dstStr = line.operands().get(1).trim();

        if (!immStr.startsWith("#")) {
            throw new IllegalArgumentException(
                "Linha " + line.lineNumber() + ": MOVEQ exige imediato na origem (ex: MOVEQ #10, D0)"
            );
        }

        int data = OperandUtils.parseLiteral(immStr.substring(1), line.lineNumber());
        if (data < -128 || data > 127) {
            throw new IllegalArgumentException(
                "Linha " + line.lineNumber() + ": MOVEQ imediato fora da faixa de 8 bits (-128..127): " + data
            );
        }

        int dn = OperandUtils.parseDataRegister(dstStr, line.lineNumber());
        int opcode = 0x7000 | ((dn & 0x7) << 9) | (data & 0xFF);
        return List.of(opcode);
    }
}