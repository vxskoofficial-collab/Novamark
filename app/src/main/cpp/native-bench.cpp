#include <jni.h>
#include <vector>
#include <thread>
#include <atomic>
#include <chrono>
#include <cmath>
#include <cstdint>
#include <algorithm>
#include <EGL/egl.h>
#include <GLES3/gl3.h>

extern "C" JNIEXPORT jdouble JNICALL Java_com_novamark_MainActivity_nativeCpuBench(JNIEnv*, jobject, jint seconds, jint threads) {
 const int workers=std::max(1,std::min((int)threads,32)); std::atomic<uint64_t> total{0}; std::vector<std::thread> pool;
 auto deadline=std::chrono::steady_clock::now()+std::chrono::seconds(std::max(1,(int)seconds));
 for(int t=0;t<workers;++t) pool.emplace_back([&,t](){ uint64_t count=0; volatile double x=0.123+t;
  while(std::chrono::steady_clock::now()<deadline){ for(int i=1;i<=2048;++i) x=std::sin(x+i*0.00013)*std::cos(i*0.0017)+std::sqrt(i); count+=2048; }
  total.fetch_add(count,std::memory_order_relaxed); });
 for(auto& th:pool) th.join(); return (double)total.load()/std::max(1,(int)seconds);
}
extern "C" JNIEXPORT jdouble JNICALL Java_com_novamark_MainActivity_nativeRamBench(JNIEnv*, jobject, jint mb) {
 size_t bytes=(size_t)std::max(16,std::min((int)mb,512))*1024*1024, n=bytes/sizeof(uint64_t);
 std::vector<uint64_t> mem(n); for(size_t i=0;i<n;++i) mem[i]=i^0xA5A5A5A5ULL; volatile uint64_t checksum=0;
 auto start=std::chrono::steady_clock::now();
 for(int pass=0;pass<5;++pass){ for(size_t i=0;i<n;++i) mem[i]=mem[i]*1664525ULL+1013904223ULL; for(size_t i=0;i<n;i+=8) checksum+=mem[i]; }
 double sec=std::chrono::duration<double>(std::chrono::steady_clock::now()-start).count();
 return sec>0 ? (double(bytes)*5.0/sec/1e9) : 0.0;
}
static GLuint shader(GLenum type,const char* src){ GLuint s=glCreateShader(type); glShaderSource(s,1,&src,nullptr); glCompileShader(s); GLint ok=0; glGetShaderiv(s,GL_COMPILE_STATUS,&ok); if(!ok){glDeleteShader(s);return 0;} return s; }
extern "C" JNIEXPORT jdouble JNICALL Java_com_novamark_MainActivity_nativeGpuBench(JNIEnv*, jobject, jint w, jint h, jint frames) {
 EGLDisplay d=eglGetDisplay(EGL_DEFAULT_DISPLAY); EGLint ma=0,mi=0; if(d==EGL_NO_DISPLAY||!eglInitialize(d,&ma,&mi))return 0;
 const EGLint ca[]={EGL_RENDERABLE_TYPE,EGL_OPENGL_ES3_BIT,EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_NONE};
 EGLConfig cfg; EGLint n=0; if(!eglChooseConfig(d,ca,&cfg,1,&n)||!n){eglTerminate(d);return 0;}
 const EGLint pa[]={EGL_WIDTH,std::max(64,(int)w),EGL_HEIGHT,std::max(64,(int)h),EGL_NONE}; EGLSurface s=eglCreatePbufferSurface(d,cfg,pa);
 const EGLint xa[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE}; EGLContext c=eglCreateContext(d,cfg,EGL_NO_CONTEXT,xa);
 if(s==EGL_NO_SURFACE||c==EGL_NO_CONTEXT||!eglMakeCurrent(d,s,s,c)){if(c!=EGL_NO_CONTEXT)eglDestroyContext(d,c);if(s!=EGL_NO_SURFACE)eglDestroySurface(d,s);eglTerminate(d);return 0;}
 const char* vsSrc="#version 300 es\nvoid main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(p*2.0-1.0,0,1);}";
 const char* fsSrc="#version 300 es\nprecision highp float;out vec4 color;void main(){vec2 uv=gl_FragCoord.xy/vec2(720.0,1280.0);float v=0.0;for(int i=0;i<96;i++){v+=sin(float(i)*0.07+uv.x*13.0)*cos(float(i)*0.05+uv.y*17.0);}color=vec4(abs(sin(v)),abs(cos(v)),abs(sin(v*0.4)),1.0);}";
 GLuint vs=shader(GL_VERTEX_SHADER,vsSrc),fs=shader(GL_FRAGMENT_SHADER,fsSrc); if(!vs||!fs){if(vs)glDeleteShader(vs);if(fs)glDeleteShader(fs);eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);eglDestroyContext(d,c);eglDestroySurface(d,s);eglTerminate(d);return 0;}
 GLuint p=glCreateProgram();glAttachShader(p,vs);glAttachShader(p,fs);glLinkProgram(p);GLint linked=0;glGetProgramiv(p,GL_LINK_STATUS,&linked);
 if(!linked){glDeleteProgram(p);glDeleteShader(vs);glDeleteShader(fs);eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);eglDestroyContext(d,c);eglDestroySurface(d,s);eglTerminate(d);return 0;}
 glViewport(0,0,std::max(64,(int)w),std::max(64,(int)h));glUseProgram(p);glDisable(GL_DITHER);glFinish();auto start=std::chrono::steady_clock::now();
 for(int i=0;i<std::max(1,(int)frames);++i){glDrawArrays(GL_TRIANGLES,0,3);glFinish();}
 double sec=std::chrono::duration<double>(std::chrono::steady_clock::now()-start).count();
 glDeleteProgram(p);glDeleteShader(vs);glDeleteShader(fs);eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);eglDestroyContext(d,c);eglDestroySurface(d,s);eglTerminate(d);
 return sec>0?(double)frames/sec:0;
}
