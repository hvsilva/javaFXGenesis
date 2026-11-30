package instruction;

import cpu.EffectiveAddress;

public record Instruction(
        InstructionType type,
        OperandSize size,
        int opcode,
        EffectiveAddress source,
        EffectiveAddress destination,
        int immediate,
        int byteLength
) {
}