package instruction;

import java.util.List;
import java.util.Map;

import assembler.InstructionEncoder;
import assembler.OperandUtils;
import assembler.ParsedLine;

//NAME
//STOP -- Load Status Register and Stop
//
//SYNOPSIS
//STOP #<data>
//
//Size = Word
//
//FUNCTION
//The immediate operand is moved into the entire status register,
//and the processor stops fetching and executing further instructions
//until a trace, interrupt, or reset exception occurs.
//Privileged instruction (requires supervisor mode).
//
//FORMAT
//-----------------------------------------------------------------
//|15 |14 |13 |12 |11 |10 | 9 | 8 | 7 | 6 | 5 | 4 | 3 | 2 | 1 | 0 |
//|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
//| 0 | 1 | 0 | 0 | 1 | 1 | 1 | 0 | 0 | 1 | 1 | 1 | 0 | 0 | 1 | 0 |
//-----------------------------------------------------------------
//Fixed opcode: $4E72, followed by a 16-bit immediate word for SR.
//
//REGISTER
//Immediate operand (#<data>, 16 bits) is loaded into the Status Register (SR).
//
//SIZE
//Word (16-bit immediate value)
//
//RESULT
//X - Set according to immediate operand.
//N - Set according to immediate operand.
//Z - Set according to immediate operand.
//V - Set according to immediate operand.
//C - Set according to immediate operand.
public final class STOP implements InstructionEncoder {
    @Override
    public List<Integer> encode(ParsedLine line, int pc, Map<String, Integer> labels, boolean pass1) {
        OperandUtils.requireOperands(line, 1);
        String immStr = line.operands().get(0).trim();
        if (!immStr.startsWith("#")) {
            throw new IllegalArgumentException(
                "Linha " + line.lineNumber() + ": STOP exige imediato (ex: STOP #$2700)"
            );
        }
        int srImm = OperandUtils.parseLiteral(immStr.substring(1), line.lineNumber()) & 0xFFFF;
        return List.of(0x4E72, srImm);
    }
}