package cpu;

import assembler.Instruction;
import memory.MemoryBus;

public class CPU68000 {
    private final MemoryBus bus;
    private final StatusRegister statusRegister;
    private final RegisterBank registers;
    private final InstructionDecoder decoder;
    private final InstructionExecutor executor;
    private boolean stopped;

    public CPU68000(MemoryBus bus) {
        this.bus = bus;
        this.statusRegister = new StatusRegister();
        this.registers = new RegisterBank(statusRegister);
        this.decoder = new InstructionDecoder();
        this.executor = new InstructionExecutor();
        this.stopped = false;
    }

    /**
     * Inicializa SSP (endereço $000000) e PC (endereço $000004) pelos vetores de reset.
     */
    public void reset() {
        statusRegister.setValue(0x2700);
        registers.setSSP(bus.readLong(0x000000));
        registers.setPC(bus.readLong(0x000004));
        stopped = false;
    }
    

    /**
     * Inicializa a CPU para executar um programa Assembly carregado na RAM.
     *
     * Diferentemente do reset tradicional, não consulta os vetores da ROM.
     */
    public void initializeAssembly(int initialStackPointer, int initialProgramCounter) {
        statusRegister.setValue(0x2700);

        registers.setSSP(initialStackPointer);
        registers.setPC(initialProgramCounter);

        stopped = false;
    }


    /**
     * Executa um ciclo completo: Fetch -> Decode -> Advance PC -> Execute.
     */
    public Instruction step() {
        if (stopped) {
            return null;
        }

        int currentPc = registers.getPC();
        Instruction instruction = decoder.decode(currentPc, bus);
        registers.advancePC(instruction.byteLength());
        stopped = executor.execute(instruction, registers, bus);

        return instruction;
    }

    public void runUntilStop(int maxSteps) {
        int steps = 0;
        while (!stopped && steps < maxSteps) {
            step();
            steps++;
        }
        if (!stopped) {
            throw new IllegalStateException("Limite de instruções atingido sem encontrar STOP.");
        }
    }

    public RegisterBank getRegisters() {
        return registers;
    }

    public StatusRegister getStatusRegister() {
        return statusRegister;
    }

    public boolean isStopped() {
        return stopped;
    }
}