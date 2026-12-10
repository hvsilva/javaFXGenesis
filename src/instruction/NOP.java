package instruction;

import java.util.List;
import java.util.Map;

import assembler.InstructionEncoder;
import assembler.OperandUtils;
import assembler.ParsedLine;

//NAME
//NOP -- No Operation
//
//SYNOPSIS
//NOP
//
//Size = Unsized
//
//FUNCTION
//No operation occurs. The processor state (registers and condition
//codes) is not affected, and execution proceeds to the next
//instruction after advancing the program counter.
//
//FORMAT
//-----------------------------------------------------------------
//|15 |14 |13 |12 |11 |10 | 9 | 8 | 7 | 6 | 5 | 4 | 3 | 2 | 1 | 0 |
//|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
//| 0 | 1 | 0 | 0 | 1 | 1 | 1 | 0 | 0 | 1 | 1 | 1 | 0 | 0 | 0 | 1 |
//-----------------------------------------------------------------
//Fixed opcode: $4E71
//
//REGISTER
//None.
//
//SIZE
//Unsized (16-bit fixed opcode word)
//
//RESULT
//X - Not affected.
//N - Not affected.
//Z - Not affected.
//V - Not affected.
//C - Not affected.
public final class NOP implements InstructionEncoder {
    @Override
    public List<Integer> encode(ParsedLine line, int pc, Map<String, Integer> labels, boolean pass1) {
        OperandUtils.requireOperands(line, 0);
        return List.of(0x4E71);
    }
}