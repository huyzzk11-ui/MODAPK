#include <jni.h>
#include <pthread.h>
#include <unistd.h>
#include <dlfcn.h>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <cstdint>
#include <vector>
#include <android/log.h>
#define LOG(...) __android_log_print(ANDROID_LOG_INFO,"MOD",__VA_ARGS__)

// ===== CONFIG: sua true/false o day, hoac sua file /sdcard/mod_config.txt =====
bool LAG_POTATO=false;
bool LAG_UNLOCK_FPS=true;
bool LAG_TEXTURE_LITE=true;
float POTATO_SCALE=0.75f;

// ===== FIX LAG: hook ham he thong =====
typedef void (*glViewport_t)(int,int,int,int);
typedef int (*eglSwapInterval_t)(void*,int);
typedef void (*glTexParameteri_t)(unsigned,unsigned,int);
static glViewport_t o_glViewport=nullptr;
static eglSwapInterval_t o_eglSwapInterval=nullptr;
static glTexParameteri_t o_glTexParameteri=nullptr;

extern "C" void glViewport(int x,int y,int w,int h){
    if(!o_glViewport) o_glViewport=(glViewport_t)dlsym(RTLD_NEXT,"glViewport");
    if(LAG_POTATO && w>640 && h>360){ w=(int)(w*POTATO_SCALE); h=(int)(h*POTATO_SCALE); }
    if(o_glViewport) o_glViewport(x,y,w,h);
}
extern "C" int eglSwapInterval(void* d,int interval){
    if(!o_eglSwapInterval) o_eglSwapInterval=(eglSwapInterval_t)dlsym(RTLD_NEXT,"eglSwapInterval");
    if(LAG_UNLOCK_FPS) interval=0;
    return o_eglSwapInterval?o_eglSwapInterval(d,interval):1;
}
extern "C" void glTexParameteri(unsigned target,unsigned pname,int param){
    if(!o_glTexParameteri) o_glTexParameteri=(glTexParameteri_t)dlsym(RTLD_NEXT,"glTexParameteri");
    if(LAG_TEXTURE_LITE && pname==0x2801 && param==0x2703) param=0x2701;
    if(o_glTexParameteri) o_glTexParameteri(target,pname,param);
}

// ===== SCAN RAM: Scan / Next / Freeze =====
struct Result{ uintptr_t addr; };
static std::vector<Result> results;
static uintptr_t freeze_addr=0;
static int freeze_value=0;
static bool freeze_on=false;

static bool readable(uintptr_t a){
    FILE* f=fopen("/proc/self/maps","r"); if(!f) return false;
    char line[512]; bool ok=false;
    while(fgets(line,sizeof(line),f)){
        uintptr_t s,e; char perm[8]={0};
        if(sscanf(line,"%lx-%lx %7s",&s,&e,perm)==3 && a>=s && a<e && perm[0]=='r' && perm[1]=='w'){ ok=true; break; }
    }
    fclose(f); return ok;
}
void scan_ram(int value,bool next){
    std::vector<Result> out;
    if(next){
        for(auto r:results) if(readable(r.addr) && *(int*)r.addr==value) out.push_back(r);
    }else{
        FILE* f=fopen("/proc/self/maps","r"); if(!f) return;
        char line[512];
        while(fgets(line,sizeof(line),f)){
            uintptr_t s,e; char perm[8]={0};
            if(sscanf(line,"%lx-%lx %7s",&s,&e,perm)!=3) continue;
            if(!(perm[0]=='r'&&perm[1]=='w')) continue;
            if(e-s>200*1024*1024) continue;
            for(uintptr_t a=s;a+4<=e;a+=4){
                if(*(int*)a==value){ out.push_back({a}); if(out.size()>=5000) break; }
            }
            if(out.size()>=5000) break;
        }
        fclose(f);
    }
    results=out; LOG("Scan %d -> %zu ket qua",value,results.size());
}
static void* freeze_thread(void*){
    while(true){
        if(freeze_on && freeze_addr && readable(freeze_addr)) *(int*)freeze_addr=freeze_value;
        usleep(100000);
    }
    return nullptr;
}
static void* config_thread(void*){
    while(true){
        FILE* f=fopen("/sdcard/mod_config.txt","r");
        if(f){
            char line[128];
            while(fgets(line,sizeof(line),f)){
                int v;
                if(sscanf(line,"potato=%d",&v)==1) LAG_POTATO=v;
                else if(sscanf(line,"unlock_fps=%d",&v)==1) LAG_UNLOCK_FPS=v;
                else if(sscanf(line,"texture_lite=%d",&v)==1) LAG_TEXTURE_LITE=v;
                else if(sscanf(line,"scan=%d",&v)==1) scan_ram(v,false);
                else if(sscanf(line,"next=%d",&v)==1) scan_ram(v,true);
                else if(sscanf(line,"freeze=%d",&v)==1 && !results.empty()){
                    freeze_addr=results[0].addr; freeze_value=v; freeze_on=true;
                }
            }
            fclose(f); remove("/sdcard/mod_config.txt");
        }
        sleep(2);
    }
    return nullptr;
}
__attribute__((constructor)) void init(){
    LOG("libmod loaded");
    pthread_t t1,t2;
    pthread_create(&t1,nullptr,freeze_thread,nullptr);
    pthread_create(&t2,nullptr,config_thread,nullptr);
}
