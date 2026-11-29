package instruction;

public record Instruction(InstructionType type, int opcode, int sourceReg, int destReg, int immediate, int byteLength) {
}