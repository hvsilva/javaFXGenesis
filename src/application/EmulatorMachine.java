package application;

import cpu.CPU68000;
import memory.Memory;
import memory.Ram;
import vdp.Vdp;

public final class EmulatorMachine {

    private static final int MEMORY_SIZE = 16 * 1024 * 1024;

    private static final int RAM_START = 0x00FF0000;
    private static final int RAM_END = 0x01000000;

    private static final int DEFAULT_STACK_POINTER = 0x00FFE000;

    private final Ram ram;
    private final Vdp vdp;
    private final Memory memory;
    private final CPU68000 cpu;

    public EmulatorMachine() {

        // 1. Cria a memória RAM
        this.ram = new Ram(MEMORY_SIZE);

        // 2. Cria o controlador de vídeo
        this.vdp = new Vdp();

        // 3. Cria o barramento e conecta RAM e VDP
        this.memory = new Memory(ram, vdp);

        // 4. Cria a CPU e conecta ao barramento
        this.cpu = new CPU68000(memory);
    }

    // =====================================================
    // Componentes da máquina
    // =====================================================
    public Ram getRam() {
        return ram;
    }

    public Vdp getVdp() {
        return vdp;
    }

    public Memory getMemory() {
        return memory;
    }

    public CPU68000 getCpu() {
        return cpu;
    }

    // =====================================================
    // Inicialização da CPU
    // =====================================================
    public void initialize(int initialStackPointer,
                           int initialProgramCounter) {

    	prepareWorkRam();
    	
        // Vetor inicial de Stack Pointer
        memory.writeLong(0x000000, initialStackPointer);

        // Vetor inicial de Program Counter
        memory.writeLong(0x000004, initialProgramCounter);

        // CPU lê os vetores e inicializa seus registradores
        cpu.reset();
    }
    
    public void prepareWorkRam() {
        ram.clearRange(RAM_START, RAM_END);
        vdp.reset();
    }

    public void resetCpu() {
        cpu.reset();
    }
}