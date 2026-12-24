#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <jni.h>
#include <string>
#include <cstdio>
extern "C" {
 __declspec(dllexport) DWORD NvOptimusEnablement=1;
 __declspec(dllexport) DWORD AmdPowerXpressRequestHighPerformance=1;
}
int launch(){
 SetProcessDPIAware();
 wchar_t path[32768];
 if(!GetModuleFileNameW(nullptr,path,32768))return 1;
 std::wstring root(path);
 root.resize(root.find_last_of(L"\\"));
 if(!SetCurrentDirectoryW(root.c_str()))return 2;
 auto bin=root+L"\\runtime\\bin";
 if(!SetDllDirectoryW(bin.c_str()))return 3;
 auto lib=LoadLibraryW((bin+L"\\server\\jvm.dll").c_str());
 if(!lib)return 4;
 auto create=(decltype(&JNI_CreateJavaVM))GetProcAddress(lib,"JNI_CreateJavaVM");
 if(!create)return 5;
 JavaVM *vm=nullptr;JNIEnv *env=nullptr;
 JavaVMOption opts[]={{(char*)"-Djava.class.path=app/RuneEchoes.jar"},{(char*)"-Dsun.java2d.uiScale=1"},{(char*)"-Xmx1024m"}
#ifdef COMPAT
 ,{(char*)"-Dsun.java2d.d3d=false"}
#endif
 };
 JavaVMInitArgs init{JNI_VERSION_1_8,int(sizeof(opts)/sizeof(opts[0])),opts,JNI_FALSE};
 if(create(&vm,(void**)&env,&init)!=JNI_OK)return 6;
#ifdef PERF
 auto cls=env->FindClass("FrameTest");
#else
 auto cls=env->FindClass("MazeGame");
#endif
 if(cls && wcsstr(GetCommandLineW(),L"--gpu-check")){
  auto initGL=env->GetStaticMethodID(cls,"initGL","()Z");
  auto renderer=env->GetStaticMethodID(cls,"renderer","()Ljava/lang/String;");
  if(!initGL||!renderer||!env->CallStaticBooleanMethod(cls,initGL))return 8;
  auto name=(jstring)env->CallStaticObjectMethod(cls,renderer);
  if(!name)return 9;
  auto text=env->GetStringUTFChars(name,nullptr);
  auto report=fopen("GPU-check.txt","wb");
  if(report){fprintf(report,"%s\n",text);fclose(report);}
  env->ReleaseStringUTFChars(name,text);
  vm->DestroyJavaVM();
  return report?0:10;
 }
 auto mainID=cls?env->GetStaticMethodID(cls,"main","([Ljava/lang/String;)V"):nullptr;
 if(mainID){
  auto args=env->NewObjectArray(0,env->FindClass("java/lang/String"),nullptr);
  env->CallStaticVoidMethod(cls,mainID,args);
 }
 bool error=env->ExceptionCheck();
 if(error)env->ExceptionDescribe();
 vm->DestroyJavaVM();
 return error?7:0;
}
#ifdef PERF
int main(){return launch();}
#else
int WINAPI WinMain(HINSTANCE,HINSTANCE,LPSTR,int){
 int result=launch();
 if(result)MessageBoxW(nullptr,L"Unable to start. Please run RuneEchoes-compat.exe.",L"Rune Echoes",MB_ICONERROR);
 return result;
}
#endif


