// AArch64 right-stick guard; w5/w6 raw new RX/RY, x19 driver state.
// x12 points at an appended .bss byte (ADRP/ADD relocations).
.text
adrp x12, 0
add x12,x12,#0
ldrb w13,[x12]
strb wzr,[x12]
cbnz w13,accept
sxth w8,w5
cmp w8,#0
cneg w8,w8,lt
cmp w8,#512
b.hi accept
ldrsh w9,[x19,#0x64]
ldrsh w10,[x19,#0x66]
cmp w9,#0
cneg w8,w9,lt
cmp w8,#8192
b.lo accept
cmp w10,#0
cneg w8,w10,lt
cmp w8,#8192
b.lo accept
sxth w11,w6
subs w8,w11,w9
cneg w8,w8,lt
cmp w8,#2048
b.hi accept
subs w8,w11,w10
cneg w8,w8,lt
mov w13,#16000
cmp w8,w13
b.lo accept
mov w13,#1
strb w13,[x12]
uxth w5,w9
uxth w6,w10
accept:
strh w5,[x19,#0x64]
ldrb w8,[x19,#0xdd]
nop // replaced by branch to 0x1568
