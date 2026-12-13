/* 0.13.0 transport. Two separate binaries, each pinned to one image. */
#ifdef RESTORE_STOCK
#define IMG_NAME "STOCK V8"
#define IMG_HASH 0xfd48a4b0,0x852e3f88,0x8874cf1a,0xcce4ca2c,0xfd7225ad,0x3b40581e,0x144d69a6,0xa9f1e3cd
#else
#define IMG_NAME "ALPHA 6"
#define IMG_HASH 0x23b688c4,0x7f481ba1,0x128fb61a,0x805c63d1,0x31a98533,0x80eaef96,0xdc46b8e8,0x1dad0ff3
#endif
typedef unsigned long ul;
typedef unsigned char u8;
struct ts { long sec, ns; };
struct pollfd { int fd; short events, revents; };
#ifdef HOST_TEST
#include <unistd.h>
#include <sys/syscall.h>
#include <errno.h>
static long sc(long n,long a,long b,long c,long d,long e,long f) {
 long r=syscall(n,a,b,c,d,e,f); return r==-1?-errno:r;
}
#define N(x) SYS_##x
#else
#define N_read 63
#define N_write 64
#define N_openat 56
#define N_close 57
#define N_ioctl 29
#define N_ppoll 73
#define N_clock_gettime 113
#define N_socketpair 199
#define N_exit 93
#define N_clone 220
#define N_wait4 260
#define N_nanosleep 101
#define N(x) N_##x
static inline long sc(long n,long a,long b,long c,long d,long e,long f) {
 register long x8 asm("x8")=n;
 register long x0 asm("x0")=a; register long x1 asm("x1")=b;
 register long x2 asm("x2")=c; register long x3 asm("x3")=d;
 register long x4 asm("x4")=e; register long x5 asm("x5")=f;
 asm volatile("svc #0" : "+r"(x0) : "r"(x8),"r"(x1),"r"(x2),"r"(x3),"r"(x4),"r"(x5):"memory"); return x0;
}
#endif
static long now(void) { struct ts t; if(sc(N(clock_gettime),1,(long)&t,0,0,0,0)<0) return -1; return t.sec*1000+t.ns/1000000; }
static void closefd(int fd) { sc(N(close),fd,0,0,0,0,0); }
static void out(const char *p,ul n) { while(n) { long k=sc(N(write),1,(long)p,n,0,0,0); if(k==-4) continue; if(k<=0) return; p+=k;n-=k; } }
#define SAY(s) out(s,sizeof(s)-1)
/* Wait only until absolute monotonic deadline; EINTR cannot extend it.
 * Returns 1 ready, 0 timeout, negative error. Read queued bytes on HUP. */
static int waitfd(int fd,short events,long deadline) {
 for(;;) { long t=now(); if(t<0) return -1; long left=deadline-t; if(left<=0) return 0;
  struct ts timeout={left/1000,(left%1000)*1000000}; struct pollfd p={fd,events,0};
  long r=sc(N(ppoll),(long)&p,1,(long)&timeout,0,0,0);
  if(r==-4) continue; if(r<0) return -1; if(r==0) return 0;
  if(p.revents&events) return 1; if(p.revents&56) return -1;
 }
}
#define IMAGE_SIZE 58568
#define BLOCKS ((IMAGE_SIZE + 57) / 58)
static u8 image[IMAGE_SIZE];
static const u8 boot[]="firmware updata mode runing", normal[]="osKernel Start...\r\n";
static void zero(u8*p,ul n){while(n--)*p++=0;}
static int same(const u8*a,const u8*b,ul n){while(n--)if(*a++!=*b++)return 0;return 1;}
struct io_detail {ul done; long error; int wait_result; int eof;};
static int exact_detail(int fd,u8 *buf,ul n,int wr,long ms,struct io_detail *d){
 if(d){d->done=0;d->error=0;d->wait_result=1;d->eof=0;}
 long t=now();if(t<0){if(d)d->wait_result=-2;return -1;}long end=t+ms;
 while(n){int r=waitfd(fd,wr?4:1,end);if(r!=1){if(d)d->wait_result=r;return r;}long k=sc(wr?N(write):N(read),fd,(long)buf,n,0,0,0);if(k==-4||k==-11)continue;if(k<=0){if(d){d->error=k;d->eof=k==0;}return -1;}buf+=k;n-=k;if(d)d->done+=k;}return 1;
}
static int exact(int fd,u8 *buf,ul n,int wr,long ms){return exact_detail(fd,buf,n,wr,ms,0);}
static int delay(long ms){long t=now();if(t<0)return -1;long end=t+ms;for(;;){t=now();if(t<0)return -1;long left=end-t;if(left<=0)return 0;struct ts d={left/1000,(left%1000)*1000000};long r=sc(N(nanosleep),(long)&d,0,0,0,0,0);if(r<0&&r!=-4)return -1;}}
static void number(ul v){char b[24];int n=0;do{b[n++]=(char)('0'+v%10);v/=10;}while(v);while(n)out(&b[--n],1);}
static void progress(const char *p,ul n,unsigned v){out(p,n);number(v);SAY("\n");}
#define PROGRESS(s,v) progress(s,sizeof(s)-1,v)
static void block_event(const char *tag,ul len,unsigned i){out(tag,len);number(i);SAY(" T_MS ");long t=now();number(t<0?0:(ul)t);SAY("\n");}
#define BLOCK_EVENT(s,i) block_event(s,sizeof(s)-1,i)
static void hexbytes(const u8 *p,ul n){const char hex[]="0123456789abcdef";for(ul i=0;i<n;i++){char b[2]={hex[p[i]>>4],hex[p[i]&15]};out(b,2);}}
static void io_failure(unsigned i,int wr,int r,struct io_detail*d,const u8*rx){
 BLOCK_EVENT("FAILED_BLOCK ",i);if(wr){SAY("IO_WRITE\n");}else{SAY("IO_READ\n");}
 PROGRESS("IO_BYTES ",d->done);
 if(r==0){SAY("IO_TIMEOUT\n");}else if(d->wait_result==-2){SAY("IO_CLOCK_ERROR\n");}else if(d->wait_result<0){SAY("IO_POLL_OR_CLOCK_ERROR\n");}else if(d->error<0){PROGRESS("IO_ERRNO ",(unsigned)-d->error);}else if(d->eof){SAY("IO_EOF\n");}else{SAY("IO_UNKNOWN_ERROR\n");}
 if(!wr){SAY("PARTIAL_ACK_HEX ");hexbytes(rx,d->done);SAY("\n");}
}
/* SHA-256 for exact candidate whitelist, independent of host. */
typedef unsigned int u32;
static const u32 K[64]={0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2};
static u32 rr(u32 x,int n){return (x>>n)|(x<<(32-n));}
static void sha_block(u32*h,const u8*p){u32 w[64];for(int i=0;i<16;i++)w[i]=((u32)p[4*i]<<24)|((u32)p[4*i+1]<<16)|((u32)p[4*i+2]<<8)|p[4*i+3];for(int i=16;i<64;i++){u32 x=w[i-15],y=w[i-2];w[i]=w[i-16]+(rr(x,7)^rr(x,18)^(x>>3))+w[i-7]+(rr(y,17)^rr(y,19)^(y>>10));}u32 a=h[0],b=h[1],c=h[2],d=h[3],e=h[4],f=h[5],g=h[6],v=h[7];for(int i=0;i<64;i++){u32 t=v+(rr(e,6)^rr(e,11)^rr(e,25))+((e&f)^(~e&g))+K[i]+w[i],s=(rr(a,2)^rr(a,13)^rr(a,22))+((a&b)^(a&c)^(b&c));v=g;g=f;f=e;e=d+t;d=c;c=b;b=a;a=t+s;}h[0]+=a;h[1]+=b;h[2]+=c;h[3]+=d;h[4]+=e;h[5]+=f;h[6]+=g;h[7]+=v;}
static int stock_ok(void){u32 h[8]={0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19};for(ul i=0;i+64<=IMAGE_SIZE;i+=64)sha_block(h,image+i);u8 tail[128];zero(tail,128);ul n=IMAGE_SIZE%64;for(ul i=0;i<n;i++)tail[i]=image[IMAGE_SIZE-n+i];tail[n]=128;ul size=n<56?64:128;ul bits=IMAGE_SIZE*8UL;for(int i=0;i<8;i++)tail[size-1-i]=(u8)(bits>>(8*i));sha_block(h,tail);if(size==128)sha_block(h,tail+64);const u32 expected[8]={IMG_HASH};for(int i=0;i<8;i++)if(h[i]!=expected[i])return 0;return 1;}
static int load_image(void){ul got=0;while(got<IMAGE_SIZE){long n=sc(N(read),0,(long)(image+got),IMAGE_SIZE-got,0,0,0);if(n==-4)continue;if(n<=0)return 0;got+=n;}u8 extra;long r;do{r=sc(N(read),0,(long)&extra,1,0,0,0);}while(r==-4);return r==0&&stock_ok();}
static void frame(unsigned i,u8*p,u8*a){zero(p,64);zero(a,64);unsigned remaining=IMAGE_SIZE-58*i; unsigned n=remaining<58?remaining:58,sum=0;for(unsigned j=0;j<n;j++){p[6+j]=image[58*i+j];sum+=p[6+j];}p[0]=(u8)sum;p[1]=(u8)(sum>>8);p[2]=n;p[3]=2;p[4]=(u8)i;p[5]=(u8)(i>>8);for(int j=2;j<6;j++)a[j]=p[j];}
/* Streaming marker detection handles fragmented markers and up to 64 KiB noise.
 * Reject contradictory marker and bytes after marker in the same read. */
static int marker(int fd,const u8*want,ul wn,const u8*bad,ul bn,long ms){u8 b[256],win[32];ul count=0,used=0;long t=now();if(t<0)return -1;long end=t+ms;while(count<65536){int r=waitfd(fd,1,end);if(r!=1)return r;long n=sc(N(read),fd,(long)b,sizeof(b),0,0,0);if(n==-4||n==-11)continue;if(n<=0)return -1;for(long j=0;j<n;j++){if(++count>65536)return -1;if(used==sizeof(win)){for(ul k=1;k<used;k++)win[k-1]=win[k];used--;}win[used++]=b[j];if(used>=bn&&same(win+used-bn,bad,bn))return -2;if(used>=wn&&same(win+used-wn,want,wn))return j==n-1?1:-2;}}return -1;}
struct result {unsigned sent,acked,quit,started;int code;};
#ifndef ENGINE_SIM
/* Never write before an explicit per-session authorization file exists.
 * Unexpected UART input or expiry fails closed before any write. */
static int wait_arm(int fd){
 long start=now();if(start<0)return 0;long end=start+45000;
 SAY("WAIT_ARM\n");
 while(now()>=0 && now()<end){
  if(waitfd(fd,1,now()+100)!=0)return 0;
  long f=sc(N(openat),-100,(long)"arm",0x80000,0,0,0);
  if(f>=0){closefd((int)f);SAY("ARM_CONFIRMED\n");return 1;}
  if(f!=-2)return 0;
 }
 return 0;
}
#endif
static struct result transfer(int fd,int fast){
 struct result r={0,0,0,0,0};u8 p[64],a[64],rx[64];struct io_detail d;
 SAY("WAIT_BOOT_MARKER\n");int x=marker(fd,boot,sizeof(boot)-1,normal,sizeof(normal)-1,fast?500:35000);
 if(x!=1){r.code=10;goto end;}SAY("BOOT_MARKER VERIFIED\n");
#ifndef ENGINE_SIM
 if(!wait_arm(fd)){SAY("ARM_TIMEOUT_OR_UNEXPECTED_RX\n");r.code=18;goto end;}
#endif
 /* Same four-second pre-send delay as 0.7.0 in the timed simulator. */
 if(!fast){for(unsigned n=4;n;n--){PROGRESS("PREWRITE_COUNTDOWN ",n);if(delay(1000)<0){r.code=17;goto end;}}if(waitfd(fd,1,now()+5)!=0){r.code=17;goto end;}}
 SAY("FIRST_WRITE_ATTEMPT\n");
 for(unsigned i=0;i<BLOCKS;i++){
  frame(i,p,a);BLOCK_EVENT("TX_BLOCK ",i);
  x=exact_detail(fd,p,64,1,1000,&d);if(x!=1){io_failure(i,1,x,&d,rx);r.code=11;goto end;}r.sent++;
  x=exact_detail(fd,rx,64,0,i==0?5000:(fast?150:1000),&d);if(x!=1){io_failure(i,0,x,&d,rx);r.code=12;goto end;}
  if(!same(rx,a,64)){BLOCK_EVENT("FAILED_BLOCK ",i);SAY("ACK_MISMATCH_HEX ");hexbytes(rx,64);SAY("\n");r.code=13;goto end;}
  r.acked++;BLOCK_EVENT("ACK_BLOCK ",i);PROGRESS("PROGRESS_ACK ",r.acked);
  if(!fast&&delay(18)<0){r.code=14;goto end;}
 }
 SAY("SENDING_QUIT\n");zero(p,64);p[3]=3;if(exact(fd,p,64,1,1000)!=1){r.code=15;goto end;}r.quit=1;
 SAY("WAIT_STARTUP_MARKER\n");if(marker(fd,normal,sizeof(normal)-1,boot,sizeof(boot)-1,fast?500:5000)!=1){r.code=16;goto end;}r.started=1;SAY("STARTUP_MARKER VERIFIED\n");
end: PROGRESS("BLOCKS_SENT ",r.sent);PROGRESS("ACKS_VERIFIED ",r.acked);PROGRESS("QUIT_SENT ",r.quit);PROGRESS("STARTUP_MARKER ",r.started);PROGRESS("ENGINE_CODE ",r.code);return r;}
#ifdef ENGINE_SIM
/* Only a private socketpair; no UART path in this build. Fault code via stdin. */
static int peer(int fd,int fault){u8 p[64],a[64],rx[64];u8 noise[128];for(int j=0;j<128;j++)noise[j]=255;if(fault==1)return exact(fd,(u8*)normal,sizeof(normal)-1,1,1000)==1?0:1;if(exact(fd,noise,128,1,1000)!=1||exact(fd,(u8*)boot,sizeof(boot)-1,1,1000)!=1)return 1;for(unsigned i=0;i<BLOCKS;i++){frame(i,p,a);if(exact(fd,rx,64,0,i==0?8000:3000)!=1||!same(rx,p,64))return 2;if(i==7){if(fault==2)a[4]++;if(fault==3){delay(250);return 0;}if(fault==4)return 0;if(fault==5){if(exact(fd,a,17,1,1000)!=1)return 3;return 0;}if(fault==6){if(exact(fd,a,64,1,1000)!=1)return 3;}}

#ifdef DETACHED_TEST
if(delay(i==0?2400:14)<0)return 3;
#endif
if(exact(fd,a,7,1,1000)!=1||exact(fd,a+7,57,1,1000)!=1)return 3;}
zero(p,64);p[3]=3;if(exact(fd,rx,64,0,3000)!=1||!same(rx,p,64))return 4;if(fault==7){delay(600);return 0;}if(fault==8)return exact(fd,(u8*)boot,sizeof(boot)-1,1,1000)==1?0:5;return exact(fd,(u8*)normal,sizeof(normal)-1,1,1000)==1?0:5;}
static int run(void){u8 f;if(sc(N(read),0,(long)&f,1,0,0,0)!=1||f>8||!load_image()){SAY("ERROR " IMG_NAME "_OR_FAULT\n");return 2;}SAY("" IMG_NAME " SHA256 VERIFIED\n");int pair[2];if(sc(N(socketpair),1,1|0x800|0x80000,0,(long)pair,0,0)<0){SAY("ERROR SOCKETPAIR\n");return 3;}long pid=sc(N(clone),17,0,0,0,0,0);if(pid<0){closefd(pair[0]);closefd(pair[1]);SAY("ERROR CLONE\n");return 3;}if(!pid){closefd(pair[0]);int c=peer(pair[1],f);closefd(pair[1]);sc(N(exit),c,0,0,0,0,0);for(;;){}}closefd(pair[1]);
#ifdef DETACHED_TEST
struct result r=transfer(pair[0],0);
#else
struct result r=transfer(pair[0],1);
#endif
closefd(pair[0]);int status=0;long w;do{w=sc(N(wait4),pid,(long)&status,0,0,0,0);}while(w==-4);if(w!=pid){SAY("ERROR WAIT\n");return 3;}int ok=0;switch(f){case 0:ok=!r.code&&r.sent==BLOCKS&&r.acked==BLOCKS&&r.quit&&r.started&&status==0;break;case 1:ok=r.code==10&&!r.sent&&!r.quit;break;case 2:ok=r.code==13&&r.sent==8&&r.acked==7&&!r.quit;break;case 3:case 4:case 5:ok=r.code==12&&r.sent==8&&r.acked==7&&!r.quit;break;case 6:ok=r.code==13&&r.sent==9&&r.acked==8&&!r.quit;break;case 7:case 8:ok=r.code==16&&r.acked==BLOCKS&&r.quit&&!r.started;break;}if(ok){SAY("NATIVE ENGINE TEST PASS\n");return 0;}SAY("NATIVE ENGINE TEST FAIL\n");return 4;}
#else
/* Candidate-only hardware transport. No UART settings changed. */
struct term {unsigned int in,out,ctl,local;u8 line,cc[19];};
static int run(void){if(!load_image()){SAY("ERROR " IMG_NAME " SHA256\n");return 2;}SAY("" IMG_NAME " SHA256 VERIFIED\n");int fd=(int)sc(N(openat),-100,(long)"/dev/ttyHS1",0x80902,0,0,0);if(fd<3){if(fd>=0)closefd(fd);SAY("ERROR OPEN\n");return 3;}int locked=0,rc=3,ex=-1;struct term term;if(sc(N(ioctl),fd,0x5401,(long)&term,0,0,0)<0||(term.ctl&0x8000117fU)!=0x1032||!(term.ctl&0x80)||(term.in&0x15e8)||(term.out&1)||(term.local&0x4b)){SAY("ERROR TERMIOS\n");goto end;}if(sc(N(ioctl),fd,0x80045440,(long)&ex,0,0,0)<0||ex!=0||sc(N(ioctl),fd,0x540c,0,0,0,0)<0){SAY("ERROR EXCLUSIVE\n");goto end;}locked=1;if(sc(N(ioctl),fd,0x80045440,(long)&ex,0,0,0)<0||ex!=1){SAY("ERROR EXCLUSIVE VERIFY\n");goto end;}SAY("READY " IMG_NAME " UART\n");struct result r=transfer(fd,0);rc=r.code;end:if(locked&&sc(N(ioctl),fd,0x540d,0,0,0,0)<0){SAY("ERROR RELEASE\n");rc=20;}closefd(fd);return rc;}
#endif
#ifdef HOST_TEST
int main(void){return run();}
#else
__attribute__((noreturn)) void _start(void){sc(N(exit),run(),0,0,0,0,0);for(;;){}}
#endif
