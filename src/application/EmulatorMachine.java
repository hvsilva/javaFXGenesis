
package application;

import java.util.Objects;

import cpu.CPU68000;
import memory.MemoryController;
import memory.Ram;
import memory.Rom;
import vdp.Vdp;

public final class EmulatorMachine {

    private static final int RAM_SIZE = 64 * 1024;

    private static final int RAM_START = 0x00FF0000;

    private static final int RAM_END = 0x01000000;

    public static final int PROGRAM_START = 0x00FF0100;

    private static final int DEFAULT_STACK_POINTER = 0x00FFFE00;

    private final Ram ram;
    private final Rom rom;
    private final Vdp vdp;
    private final MemoryController memory;
    private final CPU68000 cpu;

    // =====================================================
    // Construtores
    // =====================================================

    /**
     * Cria uma máquina para desenvolvimento Assembly,
     * sem necessidade de ROM externa.
     */
    public EmulatorMachine() {
        this((Rom) null);
    }

    /**
     * Cria uma máquina para executar um cartucho.
     */
    public EmulatorMachine(byte[] romImage) {

        this(
            new Rom(
                Objects.requireNonNull(
                    romImage,
                    "A imagem da ROM não pode ser nula."
                )
            )
        );
    }

    /**
     * Construtor interno compartilhado pelos dois modos.
     */
    private EmulatorMachine(Rom rom) {

        // 1. Cria a memória RAM física
        this.ram = new Ram(RAM_SIZE);

        // 2. Armazena a ROM do cartucho, quando disponível
        this.rom = rom;

        // 3. Cria o controlador de vídeo
        this.vdp = new Vdp();

        // 4. Conecta os dispositivos ao barramento
        this.memory = new MemoryController(ram, rom, vdp);

        // 5. Cria a CPU conectada ao barramento
        this.cpu = new CPU68000(memory);
    }

    // =====================================================
    // Componentes da máquina
    // =====================================================

    public Ram getRam() {
        return ram;
    }

    public Rom getRom() {
        return rom;
    }

    public Vdp getVdp() {
        return vdp;
    }

    public MemoryController getMemory() {
        return memory;
    }

    public CPU68000 getCpu() {
        return cpu;
    }

    // =====================================================
    // Inicialização Assembly
    // =====================================================

    /**
     * Inicializa a máquina para executar programas Assembly na RAM.
     */
    public void initializeAssembly() {

        prepareWorkRam();

        cpu.initializeAssembly(
            DEFAULT_STACK_POINTER,
            PROGRAM_START
        );
    }

    // =====================================================
    // Inicialização Cartucho
    // =====================================================

    /**
     * Inicializa a máquina utilizando os vetores de reset da ROM.
     */
    public void initialize() {

        if (rom == null) {
            throw new IllegalStateException(
                "Não existe ROM carregada para inicializar o cartucho."
            );
        }

        prepareWorkRam();

        // A CPU lê os vetores iniciais diretamente da ROM.
        cpu.reset();
    }

    // =====================================================
    // Preparação da memória
    // =====================================================

    public void prepareWorkRam() {

        memory.clearRange(RAM_START, RAM_END);

        vdp.reset();
    }

    // =====================================================
    // Reset da CPU
    // =====================================================

    public void resetCpu() {

        if (rom == null) {
            initializeAssembly();
        } else {
            cpu.reset();
        }
    }
}
