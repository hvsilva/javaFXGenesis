package cpu;

import instruction.Instruction;

public class InstructionExecutor {

    /**
     * Executa a instrução decodificada.
     * @return true se a instrução colocou a CPU em estado STOP.
     */
    public boolean execute(Instruction instr, RegisterBank regs) {
        StatusRegister sr = regs.getSR();

        return switch (instr.type()) {
            case MOVEQ -> {
                int val = instr.immediate();
                regs.setD(instr.destReg(), val);
                sr.updateLogicFlags32(val);
                yield false;
            }
            case ADD_L_DN_TO_DN -> {
                int src = regs.getD(instr.sourceReg());
                int dst = regs.getD(instr.destReg());
                int result = dst + src;
                regs.setD(instr.destReg(), result);
                sr.updateAddFlags32(src, dst, result);
                yield false;
            }
            case SUB_L_DN_TO_DN -> {
                int src = regs.getD(instr.sourceReg());
                int dst = regs.getD(instr.destReg());
                int result = dst - src;
                regs.setD(instr.destReg(), result);
                sr.updateSubFlags32(src, dst, result);
                yield false;
            }
            case STOP -> {
                if (!sr.isSupervisor()) {
                    throw new IllegalStateException("Privilege Violation: STOP exige modo Supervisor.");
                }
                sr.setValue(instr.immediate());
                yield true;
            }
            case ILLEGAL -> throw new UnsupportedOperationException(
                    String.format("Illegal Instruction: $%04X", instr.opcode())
            );
        };
    }
}