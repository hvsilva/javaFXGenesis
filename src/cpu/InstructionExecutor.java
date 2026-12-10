package cpu;

import assembler.Instruction;
import assembler.OperandSize;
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
            
            case LEA -> {
                EffectiveAddress src = instr.source();
                int effectiveAddress = switch (src.mode()) {
                    case INDIRECT -> regs.getA(src.register());
                    case DISPLACEMENT -> regs.getA(src.register()) + (short) src.extensionValue();
                    case ABS_SHORT -> (short) src.extensionValue();
                    case ABS_LONG -> src.extensionValue();
                    case PC_DISPLACEMENT -> {
                        // Em tempo de execução, o PC já avançou para a palavra de extensão (pc + 2)
                        // Se precisar do PC exato da instrução, vale passar/guardar pc ou ajustar conforme seu CPU68000
                        yield src.extensionValue();
                    }
                    default -> throw new UnsupportedOperationException(
                            "Modo <ea> não suportado em LEA: " + src.mode()
                    );
                };

                instr.destination().write(effectiveAddress, OperandSize.LONG, regs, bus);
                // LEA não altera nenhuma flag do Status Register
                yield false;
            }
            
            case DBF -> {
                int regIdx = instr.destination().register();
                int currentLong = regs.getD(regIdx);

                // Decrementa apenas a word (16 bits) de Dn
                int nextWord = (currentLong - 1) & 0xFFFF;
                int updatedLong = (currentLong & 0xFFFF_0000) | nextWord;
                regs.setD(regIdx, updatedLong);

                // No 68000, DBF encerra o loop quando o contador de 16 bits chega a -1 (0xFFFF)
                if ((short) nextWord != -1) {
                    int pcAfterOpcode = regs.getPC() - 2; // ajuste para regs.getPC() + 2 se PC ainda não avançou
                    int targetAddress = pcAfterOpcode + (short) instr.immediate();
                    regs.setPC(targetAddress);
                }

                // DBF não altera flags do StatusRegister
                yield false;
            }

            case ILLEGAL -> throw new UnsupportedOperationException(
                    String.format("Illegal Instruction: $%04X", instr.opcode())
            );
        };
    }
}