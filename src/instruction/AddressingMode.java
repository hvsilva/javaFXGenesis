package instruction;

public enum AddressingMode {
    DATA_REG,          // Dn             (mode 000)
    ADDR_REG,          // An             (mode 001)
    INDIRECT,          // (An)           (mode 010)
    POST_INCREMENT,    // (An)+          (mode 011)
    PRE_DECREMENT,     // -(An)          (mode 100)
    DISPLACEMENT,      // d16(An)        (mode 101)
    INDEXED,           // d8(An, Xn)     (mode 110)
    ABS_SHORT,         // ($xxxx).W      (mode 111, reg 000)
    ABS_LONG,          // ($xxxxxxxx).L  (mode 111, reg 001)
    PC_DISPLACEMENT,   // d16(PC)        (mode 111, reg 010)
    PC_INDEXED,        // d8(PC, Xn)     (mode 111, reg 011)
    IMMEDIATE          // #<data>        (mode 111, reg 100)
}