package cpu;

import instruction.Instruction;
import memory.MemoryBus;

public class InstructionExecutor {

    public boolean execute(Instruction instr, RegisterBank regs, MemoryBus bus) {
        StatusRegister sr = regs.getSR();

        return switch (instr.type()) {
            case NOP -> false;

            case MOVEQ -> {
                int val = instr.immediate();
                instr.destination().write(val, instr.size(), regs, bus);
                sr.updateLogicFlags32(val);
                yield false;
            }

            case MOVE -> {
                int value = instr.source().read(instr.size(), regs, bus);
                instr.destination().write(value, instr.size(), regs, bus);
                sr.updateLogicFlags(value, instr.size());
                yield false;
            }

            case MOVEA -> {
                int value = instr.source().read(instr.size(), regs, bus);
                instr.destination().write(value, instr.size(), regs, bus);
                // MOVEA não altera nenhuma flag do Status Register
                yield false;
            }

            case ADD_L_DN_TO_DN -> {
                int src = instr.source().read(instr.size(), regs, bus);
                int dst = instr.destination().read(instr.size(), regs, bus);
                int result = dst + src;
                instr.destination().write(result, instr.size(), regs, bus);
                sr.updateAddFlags32(src, dst, result);
                yield false;
            }

            case SUB_L_DN_TO_DN -> {
                int src = instr.source().read(instr.size(), regs, bus);
                int dst = instr.destination().read(instr.size(), regs, bus);
                int result = dst - src;
                instr.destination().write(result, instr.size(), regs, bus);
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