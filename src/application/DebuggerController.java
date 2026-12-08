package application;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.prefs.Preferences;

import assembler.Assembler68K;
import cpu.CPU68000;
import cpu.InstructionDecoder;
import cpu.RegisterBank;
import cpu.StatusRegister;
import debugger.BinaryLoader;
import debugger.BinaryLoader.LoadResult;
import instruction.Instruction;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.FileChooser;
import memory.Memory;

public class DebuggerController {

    private static final int START_ADDRESS = 0x000400;

    @FXML private TabPane leftTabPane;
    @FXML private TextArea txtSourceCode;
    @FXML private Button btnAssemble;

    @FXML private TextField txtSearchAddress;
    @FXML private ComboBox<String> cmbSyntax;

    @FXML private TableView<DisasmRow> tblDisassembly;
    @FXML private TableColumn<DisasmRow, String> colBp;
    @FXML private TableColumn<DisasmRow, String> colAddress;
    @FXML private TableColumn<DisasmRow, String> colData;
    @FXML private TableColumn<DisasmRow, String> colInstruction;

    @FXML private TextArea txtTrace;
    @FXML private TextArea txtMemoryDump;

    @FXML private TextField tfPC, tfIRD, tfIRC, tfISP, tfUSP;
    @FXML private TextField tfD0, tfD1, tfD2, tfD3, tfD4, tfD5, tfD6, tfD7;
    @FXML private TextField tfA0, tfA1, tfA2, tfA3, tfA4, tfA5, tfA6, tfA7;

    @FXML private CheckBox cbT, cbS, cbI2, cbI1, cbI0, cbX, cbN, cbZ, cbV, cbC, cbHlt;

    @FXML private Button btnRun;
    @FXML private Button btnStep;
    @FXML private Button btnReset;
    @FXML private Label lblStatusMessage;

    private Memory memory;
    private CPU68000 cpu;
    
//    private final MiniAssembler assembler = new MiniAssembler();
    private Assembler68K assembler = new Assembler68K();
    
    private int loadedInstructionCount = 5;
    private final Set<Integer> breakpoints = new HashSet<>();
    private final ObservableList<DisasmRow> disasmRows = FXCollections.observableArrayList();
    
 // Campos adicionais na classe DebuggerController:
    @FXML private Button btnOpenBinary;

    private final BinaryLoader binaryLoader = new BinaryLoader();
    private int currentProgramStart = START_ADDRESS;
    private File loadedBinaryFile = null;
    
    private static final String PREF_LAST_ROM_DIR = "last_rom_directory";
    private final Preferences prefs = Preferences.userNodeForPackage(DebuggerController.class);

//    @FXML
//    public void initialize() {
//        cmbSyntax.setItems(FXCollections.observableArrayList("Motorola", "MIT"));
//        cmbSyntax.getSelectionModel().selectFirst();
//
//        setupDisassemblyTable();
//
//        memory = new Memory(64 * 1024);
//        cpu = new CPU68000(memory);
//
//        // Código inicial já preenchido no editor para teste imediato
//        txtSourceCode.setText("""
//                ; Teste básico Motorola 68000
//                MOVEQ   #10, D0
//                MOVEQ   #20, D1
//                ADD.L   D0, D1
//                SUB.L   D0, D1
//                STOP    #$2700
//                """);
//
//        handleAssemble();
//    }
    
    @FXML
    public void initialize() {
        cmbSyntax.setItems(FXCollections.observableArrayList("Motorola", "MIT"));
        cmbSyntax.getSelectionModel().selectFirst();

        setupDisassemblyTable();

        memory = new Memory(16 * 1024 * 1024); // 16 MB (espaço completo de 24 bits do 68000)
        cpu = new CPU68000(memory);

        // Configura apenas os vetores de reset padrão ($000000 = Pilha, $000004 = PC inicial)
        memory.writeLong(0x000000, 0x0000FF00);
        memory.writeLong(0x000004, START_ADDRESS);

        cpu.reset();
        refreshUI();
        leftTabPane.getSelectionModel().select(0); // Abre direto no Assembly Editor vazio
    }

    @FXML
    private void handleAssemble() {
        try {
            // 1. Garante que o emulador saiu do "Modo Arquivo Binário" e voltou para o "Modo Editor"
            loadedBinaryFile = null;
            currentProgramStart = START_ADDRESS;

            // 2. Limpa a área do programa anterior na memória ($000400 a $0004FF)
            memory.clearRange(START_ADDRESS, START_ADDRESS + 256);

            // 3. Configura os vetores de reset padrão
            memory.writeLong(0x000000, 0x00202208);
            memory.writeLong(0x000004, START_ADDRESS);

            // 4. Compila o texto do editor e grava na RAM em $000400
//            int wordCount = assembler.assembleAndLoad(txtSourceCode.getText(), memory, START_ADDRESS);
  
            Assembler68K.AssemblyResult result = assembler.assemble(txtSourceCode.getText(), memory, START_ADDRESS);
            int wordCount = result.bytesWritten() / 2;
            
            loadedInstructionCount = Math.max(wordCount, 6);

            breakpoints.clear();
            handleReset();

            lblStatusMessage.setText(String.format("Assembled %d words at $%06X", wordCount, START_ADDRESS));
            lblStatusMessage.setStyle("-fx-text-fill: #1a7f37; -fx-font-weight: bold;");

            // Alterna automaticamente para a aba Program (Disassembly)
            leftTabPane.getSelectionModel().select(1);
        } catch (IllegalArgumentException ex) {
            lblStatusMessage.setText("Syntax Error: " + ex.getMessage());
            lblStatusMessage.setStyle("-fx-text-fill: #cf222e; -fx-font-weight: bold;");
        }
    }

    private void setupDisassemblyTable() {
        colBp.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().bpSymbol()));
        colAddress.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().addressHex()));
        colData.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().dataHex()));
        colInstruction.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().instructionText()));

        tblDisassembly.setItems(disasmRows);

        tblDisassembly.setRowFactory(tv -> {
            TableRow<DisasmRow> row = new TableRow<>() {
                @Override
                protected void updateItem(DisasmRow item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setStyle("");
                    } else if (item.isCurrentPc()) {
                        setStyle("-fx-background-color: #1f6feb; -fx-text-fill: white;");
                    } else if (item.hasBreakpoint()) {
                        setStyle("-fx-background-color: #fde8e8; -fx-text-fill: #c81e1e; -fx-font-weight: bold;");
                    } else {
                        setStyle("");
                    }
                }
            };

            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    int addr = row.getItem().address();
                    if (breakpoints.contains(addr)) {
                        breakpoints.remove(addr);
                        lblStatusMessage.setText(String.format("Breakpoint removed at $%06X", addr));
                    } else {
                        breakpoints.add(addr);
                        lblStatusMessage.setText(String.format("Breakpoint set at $%06X", addr));
                    }
                    lblStatusMessage.setStyle("-fx-text-fill: #333333; -fx-font-weight: bold;");
                    refreshUI();
                }
            });
            return row;
        });
    }

    @FXML
    private void handleStep() {
        if (cpu.isStopped()) {
            return;
        }

        int pcBefore = cpu.getRegisters().getPC();
        Instruction instr = cpu.step();

        if (instr != null) {
        	txtTrace.appendText(String.format(
                    "%06X  %-10s  %-18s | D0=%08X  D1=%08X  D2=%08X  D3=%08X  SR=%04X%n",
                    pcBefore,
                    formatDataWords(pcBefore, instr.byteLength()),
                    formatAssembly(instr),
                    cpu.getRegisters().getD(0),
                    cpu.getRegisters().getD(1),
                    cpu.getRegisters().getD(2),
                    cpu.getRegisters().getD(3),
                    cpu.getStatusRegister().getValue()
            ));
        }

        lblStatusMessage.setStyle("-fx-text-fill: #333333; -fx-font-weight: bold;");
        lblStatusMessage.setText(cpu.isStopped() ? "CPU Halted (STOP)" : "Single step executed");
        refreshUI();
    }

    @FXML
    private void handleRun() {
        int safetyLimit = 500;
        int steps = 0;

        while (!cpu.isStopped() && steps < safetyLimit) {
            if (steps > 0 && breakpoints.contains(cpu.getRegisters().getPC())) {
                lblStatusMessage.setStyle("-fx-text-fill: #cf222e; -fx-font-weight: bold;");
                lblStatusMessage.setText(String.format("Breakpoint reached at $%06X", cpu.getRegisters().getPC()));
                refreshUI();
                return;
            }
            handleStep();
            steps++;
        }
    }

    @FXML
    private void handleReset() {
        if (loadedBinaryFile != null) {
            // Modo Arquivo Binário: recarrega o arquivo original do disco na memória
            try {
                LoadResult result = binaryLoader.load(loadedBinaryFile.toPath(), memory, START_ADDRESS);
                currentProgramStart = result.entryPoint();
            } catch (IOException ex) {
                lblStatusMessage.setStyle("-fx-text-fill: #cf222e; -fx-font-weight: bold;");
                lblStatusMessage.setText("Reset Error: " + ex.getMessage());
                return;
            }
        } else {
            // Modo Editor: limpa a RAM de trabalho ($000420+) e regrava o código do editor em $000400
            currentProgramStart = START_ADDRESS;
            memory.size();

            try {
                memory.clearRange(START_ADDRESS, 0x000420);
                memory.writeLong(0x000000, 0x00202208);
                memory.writeLong(0x000004, START_ADDRESS);

//                int wordCount = assembler.assembleAndLoad(txtSourceCode.getText(), memory, START_ADDRESS);
                Assembler68K.AssemblyResult result = assembler.assemble(txtSourceCode.getText(), memory, START_ADDRESS);
                int wordCount = result.bytesWritten() / 2;
                
                
                loadedInstructionCount = Math.max(wordCount, 6);
            } catch (IllegalArgumentException ignored) {
                // Mantém o estado atual caso haja erro de sintaxe no editor
            }
        }

        cpu.reset();
        cpu.getRegisters().setUSP(0x00231390);
        txtTrace.clear();
        lblStatusMessage.setStyle("-fx-text-fill: #333333; -fx-font-weight: bold;");
        lblStatusMessage.setText(String.format("CPU Reset (PC=$%06X)", currentProgramStart));
        refreshUI();
    }

    private void refreshUI() {
        RegisterBank regs = cpu.getRegisters();
        StatusRegister sr = cpu.getStatusRegister();
        int pc = regs.getPC();

        tfPC.setText(String.format("%08X", pc));
        tfIRD.setText(String.format("%04X", memory.readWord(pc)));
        tfIRC.setText(String.format("%04X", memory.readWord(pc + 2)));
        tfISP.setText(String.format("%08X", regs.getSSP()));
        tfUSP.setText(String.format("%08X", regs.getUSP()));

        tfD0.setText(String.format("%08X", regs.getD(0)));
        tfD1.setText(String.format("%08X", regs.getD(1)));
        tfD2.setText(String.format("%08X", regs.getD(2)));
        tfD3.setText(String.format("%08X", regs.getD(3)));
        tfD4.setText(String.format("%08X", regs.getD(4)));
        tfD5.setText(String.format("%08X", regs.getD(5)));
        tfD6.setText(String.format("%08X", regs.getD(6)));
        tfD7.setText(String.format("%08X", regs.getD(7)));

        tfA0.setText(String.format("%08X", regs.getA(0)));
        tfA1.setText(String.format("%08X", regs.getA(1)));
        tfA2.setText(String.format("%08X", regs.getA(2)));
        tfA3.setText(String.format("%08X", regs.getA(3)));
        tfA4.setText(String.format("%08X", regs.getA(4)));
        tfA5.setText(String.format("%08X", regs.getA(5)));
        tfA6.setText(String.format("%08X", regs.getA(6)));
        tfA7.setText(String.format("%08X", regs.getA(7)));

        int srVal = sr.getValue();
        cbT.setSelected(sr.isFlagSet(StatusRegister.FLAG_T));
        cbS.setSelected(sr.isFlagSet(StatusRegister.FLAG_S));
        cbI2.setSelected((srVal & 0x0400) != 0);
        cbI1.setSelected((srVal & 0x0200) != 0);
        cbI0.setSelected((srVal & 0x0100) != 0);
        cbX.setSelected(sr.isFlagSet(StatusRegister.FLAG_X));
        cbN.setSelected(sr.isFlagSet(StatusRegister.FLAG_N));
        cbZ.setSelected(sr.isFlagSet(StatusRegister.FLAG_Z));
        cbV.setSelected(sr.isFlagSet(StatusRegister.FLAG_V));
        cbC.setSelected(sr.isFlagSet(StatusRegister.FLAG_C));
        cbHlt.setSelected(cpu.isStopped());

        btnStep.setDisable(cpu.isStopped());
        btnRun.setDisable(cpu.isStopped());

        rebuildDisassemblyRows(pc);
        updateMemoryDump();
    }

    private void rebuildDisassemblyRows(int currentPc) {
        disasmRows.clear();
        InstructionDecoder decoder = new InstructionDecoder();
        int addr = currentProgramStart;

        for (int i = 0; i < loadedInstructionCount; i++) {
            Instruction instr = decoder.decode(addr, memory);
            boolean isBp = breakpoints.contains(addr);
            boolean isCurrent = (addr == currentPc && !cpu.isStopped());

            disasmRows.add(new DisasmRow(
                    addr,
                    isBp ? "●" : "",
                    String.format("%06X", addr),
                    formatDataWords(addr, instr.byteLength()),
                    formatAssembly(instr),
                    isBp,
                    isCurrent
            ));
            addr += instr.byteLength();
        }
    }

    private void updateMemoryDump() {
    	int pc = cpu.getRegisters().getPC();
        if (pc >= currentProgramStart && pc < currentProgramStart + 256) {
            updateMemoryDump(currentProgramStart); // <-- Chama a nova assinatura aqui
        } else {
            updateMemoryDump(pc);                  // <-- Ou aqui, se o PC saltou para longe
        }
    }
    
    private void updateMemoryDump(int baseAddress) {
        int alignedBase = baseAddress & 0x00FF_FFF0; // Alinha em múltiplo de 16 bytes
        StringBuilder sb = new StringBuilder();

        sb.append("Address   +0   +2   +4   +6   +8   +A   +C   +E   | ASCII\n");
        sb.append("--------------------------------------------------------------------\n");

        for (int row = 0; row < 16; row++) {
            int rowAddr = (alignedBase + (row * 16)) & 0x00FF_FFFF;
            sb.append(String.format("%06X:  ", rowAddr));

            StringBuilder ascii = new StringBuilder();
            for (int offset = 0; offset < 16; offset += 2) {
                int addr = (rowAddr + offset) & 0x00FF_FFFF;
                int word = memory.readWord(addr);
                sb.append(String.format("%04X ", word));

                // Converte os 2 bytes da palavra para caracteres ASCII legíveis
                int hi = (word >>> 8) & 0xFF;
                int lo = word & 0xFF;
                ascii.append(hi >= 32 && hi <= 126 ? (char) hi : '.');
                ascii.append(lo >= 32 && lo <= 126 ? (char) lo : '.');
            }
            sb.append(" | ").append(ascii).append("\n");
        }

        txtMemoryDump.setText(sb.toString());
    }

    private String formatDataWords(int addr, int byteLength) {
        StringBuilder sb = new StringBuilder();
        for (int offset = 0; offset < byteLength; offset += 2) {
            if (offset > 0) sb.append(" ");
            sb.append(String.format("%04X", memory.readWord(addr + offset)));
        }
        return sb.toString();
    }

    private String formatAssembly(Instruction instr) {
        String suffix = switch (instr.size()) {
            case BYTE -> ".b";
            case WORD -> ".w";
            case LONG -> ".l";
        };
        return switch (instr.type()) {
            case NOP -> "nop";
            case MOVEQ -> String.format("moveq   #$%x, %s", instr.immediate() & 0xFF, instr.destination().toAssembly(instr.size()));
            case MOVE -> String.format("move%-3s %s, %s", suffix, instr.source().toAssembly(instr.size()), instr.destination().toAssembly(instr.size()));
            case MOVEA -> String.format("movea%-2s %s, %s", suffix, instr.source().toAssembly(instr.size()), instr.destination().toAssembly(instr.size()));
            case ADD_L_DN_TO_DN -> String.format("add.l   %s, %s", instr.source().toAssembly(instr.size()), instr.destination().toAssembly(instr.size()));
            case SUB_L_DN_TO_DN -> String.format("sub.l   %s, %s", instr.source().toAssembly(instr.size()), instr.destination().toAssembly(instr.size()));
            case STOP -> String.format("stop    #$%04x", instr.immediate());
            case ILLEGAL -> String.format("dc.w    $%04x", instr.opcode());
        };
    }

    public record DisasmRow(
            int address,
            String bpSymbol,
            String addressHex,
            String dataHex,
            String instructionText,
            boolean hasBreakpoint,
            boolean isCurrentPc
    ) {}
    
    @FXML
    private void handleOpenBinary() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Abrir ROM / Binário Motorola 68000");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("ROMs & Binários 68000 (*.bin, *.md, *.68k)", "*.bin", "*.md", "*.68k"),
                new FileChooser.ExtensionFilter("Todos os Arquivos (*.*)", "*.*")
        );

        // Restaura o último diretório utilizado, se ainda existir
        String lastDirPath = prefs.get(PREF_LAST_ROM_DIR, null);
        if (lastDirPath != null) {
            File lastDir = new File(lastDirPath);
            if (lastDir.exists() && lastDir.isDirectory()) {
                fileChooser.setInitialDirectory(lastDir);
            }
        }

        File selectedFile = fileChooser.showOpenDialog(btnOpenBinary.getScene().getWindow());
        if (selectedFile == null) {
            return;
        }

        // Memoriza a pasta pai do arquivo selecionado para as próximas execuções
        File parentDir = selectedFile.getParentFile();
        if (parentDir != null && parentDir.isDirectory()) {
            prefs.put(PREF_LAST_ROM_DIR, parentDir.getAbsolutePath());
        }

        try {
            LoadResult result = binaryLoader.load(selectedFile.toPath(), memory, START_ADDRESS);
            loadedBinaryFile = selectedFile;
            currentProgramStart = result.entryPoint();
//            loadedInstructionCount = Math.max(result.bytesLoaded() / 2, 16);
            loadedInstructionCount = Math.min(Math.max(result.bytesLoaded() / 2, 16), 256);	

            breakpoints.clear();
            cpu.reset();
            txtTrace.clear();
            txtSourceCode.setText(String.format(
                    "; ROM / Binário carregado: %s (%d bytes)%n; Endereço base: $%06X | Entry Point (PC): $%06X%n",
                    selectedFile.getName(),
                    result.bytesLoaded(),
                    result.baseAddress(),
                    result.entryPoint()
            ));

            lblStatusMessage.setStyle("-fx-text-fill: #1a7f37; -fx-font-weight: bold;");
            lblStatusMessage.setText(String.format(
                    "Loaded %s (%d bytes) -> PC=$%06X",
                    selectedFile.getName(),
                    result.bytesLoaded(),
                    result.entryPoint()
            ));

            leftTabPane.getSelectionModel().select(1);
            refreshUI();
        } catch (IOException | IllegalArgumentException ex) {
            lblStatusMessage.setStyle("-fx-text-fill: #cf222e; -fx-font-weight: bold;");
            lblStatusMessage.setText("Load Error: " + ex.getMessage());
        }
    }
}