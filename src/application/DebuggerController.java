package application;


import cpu.CPU68000;
import cpu.InstructionDecoder;
import cpu.RegisterBank;
import cpu.StatusRegister;
import instruction.Instruction;
import java.util.HashSet;
import java.util.Set;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import memory.Memory;

public class DebuggerController {

    private static final int START_ADDRESS = 0x000400;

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
    private final Set<Integer> breakpoints = new HashSet<>();
    private final ObservableList<DisasmRow> disasmRows = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        cmbSyntax.setItems(FXCollections.observableArrayList("Motorola", "MIT"));
        cmbSyntax.getSelectionModel().selectFirst();

        setupDisassemblyTable();

        memory = new Memory(64 * 1024);
        cpu = new CPU68000(memory);

        loadDemoProgram();
        handleReset();
    }

    private void setupDisassemblyTable() {
        colBp.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().bpSymbol()));
        colAddress.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().addressHex()));
        colData.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().dataHex()));
        colInstruction.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().instructionText()));

        tblDisassembly.setItems(disasmRows);

        // Destaque visual: azul para PC atual, vermelho para Breakpoint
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

            // Duplo clique na linha ativa/desativa Breakpoint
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
                    refreshUI();
                }
            });
            return row;
        });
    }

    private void loadDemoProgram() {
        memory.writeLong(0x000000, 0x00202208); // SSP inicial
        memory.writeLong(0x000004, START_ADDRESS); // PC inicial

        memory.loadWords(
                START_ADDRESS,
                0x700A,         // MOVEQ   #10, D0
                0x7214,         // MOVEQ   #20, D1
                0xD280,         // ADD.L   D0, D1
                0x9280,         // SUB.L   D0, D1
                0x4E72, 0x2700  // STOP    #$2700
        );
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
                    "%06X  %-10s  %-18s | D0=%08X D1=%08X SR=%04X%n",
                    pcBefore,
                    formatDataWords(pcBefore, instr.byteLength()),
                    formatAssembly(instr),
                    cpu.getRegisters().getD(0),
                    cpu.getRegisters().getD(1),
                    cpu.getStatusRegister().getValue()
            ));
        }

        lblStatusMessage.setText(cpu.isStopped() ? "CPU Halted (STOP)" : "Single step executed");
        refreshUI();
    }

    @FXML
    private void handleRun() {
        int safetyLimit = 500;
        int steps = 0;

        while (!cpu.isStopped() && steps < safetyLimit) {
            // Se já executou pelo menos 1 passo e bateu num breakpoint, pausa
            if (steps > 0 && breakpoints.contains(cpu.getRegisters().getPC())) {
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
        cpu.reset();
        cpu.getRegisters().setUSP(0x00231390);
        txtTrace.clear();
        lblStatusMessage.setText("CPU Reset (Double-click a row to toggle Breakpoint)");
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
        int addr = START_ADDRESS;

        for (int i = 0; i < 8; i++) {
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
        StringBuilder sb = new StringBuilder();
        for (int addr = START_ADDRESS; addr < START_ADDRESS + 64; addr += 16) {
            sb.append(String.format("%06X: ", addr));
            for (int offset = 0; offset < 16; offset += 2) {
                sb.append(String.format("%04X ", memory.readWord(addr + offset)));
            }
            sb.append("\n");
        }
        txtMemoryDump.setText(sb.toString());
    }

    private String formatDataWords(int addr, int byteLength) {
        if (byteLength == 4) {
            return String.format("%04X %04X", memory.readWord(addr), memory.readWord(addr + 2));
        }
        return String.format("%04X", memory.readWord(addr));
    }

    private String formatAssembly(Instruction instr) {
        return switch (instr.type()) {
            case MOVEQ -> String.format("moveq   #$%x, D%d", instr.immediate() & 0xFF, instr.destReg());
            case ADD_L_DN_TO_DN -> String.format("add.l   D%d, D%d", instr.sourceReg(), instr.destReg());
            case SUB_L_DN_TO_DN -> String.format("sub.l   D%d, D%d", instr.sourceReg(), instr.destReg());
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
}