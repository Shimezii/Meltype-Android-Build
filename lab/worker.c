// SPDX-License-Identifier: GPL-3.0-or-later
// Keep NativeAOT on a single native thread with its own stack, outside ART.
#include <jni.h>
#include <pthread.h>
#include <stdint.h>

extern int sumire_word(int64_t, int64_t, int64_t);
static pthread_mutex_t mutex=PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t changed=PTHREAD_COND_INITIALIZER;
static int ready, pending, answer;
static int64_t input[3];

static void *run(void *unused) {
    (void)unused;
    pthread_mutex_lock(&mutex);
    for (;;) {
        while(!pending) pthread_cond_wait(&changed,&mutex);
        answer=sumire_word(input[0],input[1],input[2]);
        pending=0;
        pthread_cond_signal(&changed);
    }
    return NULL;
}

// JudgeProvider serializes requests. UI and IME threads never wait on this mutex.
JNIEXPORT jint JNICALL Java_lab_sumire_Mel_judge(JNIEnv *env, jclass cls, jlong a,jlong b,jlong c) {
    (void)env; (void)cls;
    pthread_mutex_lock(&mutex);
    if(!ready){
        pthread_attr_t attr;
        pthread_t thread;
        pthread_attr_init(&attr);
        pthread_attr_setstacksize(&attr,8*1024*1024);
        pthread_attr_setdetachstate(&attr,PTHREAD_CREATE_DETACHED);
        ready=pthread_create(&thread,&attr,run,NULL)==0;
        pthread_attr_destroy(&attr);
        if(!ready){pthread_mutex_unlock(&mutex);return -1;}
    }
    input[0]=a; input[1]=b; input[2]=c;
    pending=1;
    pthread_cond_signal(&changed);
    while(pending) pthread_cond_wait(&changed,&mutex);
    int result=answer;
    pthread_mutex_unlock(&mutex);
    return result;
}
