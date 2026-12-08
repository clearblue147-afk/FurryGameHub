#include <jni.h>
#include <signal.h>
#include <unistd.h>
#include <fcntl.h>
#include <string.h>
#include <stdio.h>
#include <stdlib.h>
#include <ucontext.h>

static char g_dir[512];

static const char* signame(int sig) {
    switch (sig) {
        case SIGSEGV: return "SIGSEGV（内存访问越界/空指针）";
        case SIGABRT: return "SIGABRT（abort/断言失败）";
        case SIGBUS: return "SIGBUS（总线错误）";
        case SIGILL: return "SIGILL（非法指令）";
        case SIGFPE: return "SIGFPE（算术异常）";
        default: return "未知信号";
    }
}

static void write_file(const char* path, const char* text) {
    int fd = open(path, O_WRONLY | O_CREAT | O_TRUNC, 0600);
    if (fd < 0) return;
    size_t len = strlen(text);
    ssize_t ignored = write(fd, text, len);
    (void)ignored;
    fsync(fd);
    close(fd);
}

static void handler(int sig, siginfo_t* info, void* ctx) {
    char path[640], pending[640], msg[512];
    snprintf(path, sizeof(path), "%s/crash_native.txt", g_dir);
    snprintf(pending, sizeof(pending), "%s/crash_pending", g_dir);

    void* addr = info ? info->si_addr : NULL;
    unsigned long pc = 0;
#if defined(__x86_64__)
    if (ctx) pc = (unsigned long)((ucontext_t*)ctx)->uc_mcontext.gregs[REG_RIP];
#elif defined(__aarch64__)
    if (ctx) pc = (unsigned long)((ucontext_t*)ctx)->uc_mcontext.pc;
#endif

    snprintf(msg, sizeof(msg),
             "类型：原生崩溃（native signal）\n"
             "信号：%d %s\n"
             "地址：%p\n"
             "PC：0x%lx\n"
             "PID：%d\n"
             "说明：这是 native 层直接终止进程，Java 的 UncaughtExceptionHandler 无法捕获。\n",
             sig, signame(sig), addr, pc, (int)getpid());

    write_file(path, msg);
    write_file(pending, "1");
    _exit(128 + sig);
}

static void install_signals(void) {
    struct sigaction sa;
    memset(&sa, 0, sizeof(sa));
    sa.sa_sigaction = handler;
    sa.sa_flags = SA_SIGINFO;
    sigemptyset(&sa.sa_mask);
    sigaction(SIGSEGV, &sa, NULL);
    sigaction(SIGABRT, &sa, NULL);
    sigaction(SIGBUS, &sa, NULL);
    sigaction(SIGILL, &sa, NULL);
    sigaction(SIGFPE, &sa, NULL);
}

JNIEXPORT void JNICALL
Java_com_winlator_execompat_NativeCrashTrap_install(JNIEnv* env, jclass clazz, jstring dir) {
    const char* s = (*env)->GetStringUTFChars(env, dir, NULL);
    if (!s) return;
    strncpy(g_dir, s, sizeof(g_dir) - 1);
    g_dir[sizeof(g_dir) - 1] = 0;
    (*env)->ReleaseStringUTFChars(env, dir, s);
    install_signals();
}
