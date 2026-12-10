//NAME
//DBF -- Test Condition, Decrement, and Branch (False)
//
//SYNOPSIS
//DBF Dn,<label>
//
//Size = Word
//
//FUNCTION
//If the condition is false (always false for DBF), decrement the
//low-order word of the counter register Dn by 1. If the result is
//not equal to -1, branch to the destination location.
//
//FORMAT
//-----------------------------------------------------------------
//|15 |14 |13 |12 |11 |10 | 9 | 8 | 7 | 6 | 5 | 4 | 3 | 2 | 1 | 0 |
//|---|---|---|---|---|---|---|---|---|---|---|---|---|-----------|
//| 0 | 1 | 0 | 1 | 1 | 1 | 0 | 0 | 1 | 0 | 0 | 0 | 1 | REGISTER  |
//-----------------------------------------------------===========
//                                                       Dn (0..7)
//
//REGISTER
//Dn specifies the data register (D0..D7) used as 16-bit loop counter.
//Followed by a 16-bit signed displacement word relative to (PC + 2).
//
//SIZE
//Word (16-bit counter decrement)
//
//RESULT
//X - Not affected.
//N - Not affected.
//Z - Not affected.
//V - Not affected.
//C - Not affected.

package instruction;

import java.util.List;
import java.util.Map;

import assembler.InstructionEncoder;
import assembler.OperandUtils;
import assembler.ParsedLine;

public final class DBF implements InstructionEncoder {

    @Override
    public List<Integer> encode(ParsedLine line, int pc, Map<String, Integer> labels, boolean pass1) {
        OperandUtils.requireOperands(line, 2);
        int ln = line.lineNumber();

        String dnStr = line.operands().get(0).trim();
        String labelName = line.operands().get(1).trim();

        int dn = OperandUtils.parseDataRegister(dnStr, ln);
        int opcode = 0x50C8 | (dn & 0x7);

        if (pass1) {
            return List.of(opcode, 0x0000);
        }

        Integer targetAddr = labels.get(labelName);
        if (targetAddr == null) {
            throw new IllegalArgumentException(
                    "Linha " + ln + ": label não encontrado para DBF: " + labelName
            );
        }

        int disp = targetAddr - (pc + 2);
        if (disp < Short.MIN_VALUE || disp > Short.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "Linha " + ln + ": deslocamento fora da faixa de 16 bits (-32768..32767) para label " + labelName + ": " + disp
            );
        }

        return List.of(opcode, disp & 0xFFFF);
    }
}