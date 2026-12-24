#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <string>
extern "C" {
 __declspec(dllexport) DWORD NvOptimusEnablement=1;
 __declspec(dllexport) DWORD AmdPowerXpressRequestHighPerformance=1;
}
int WINAPI WinMain(HINSTANCE,HINSTANCE,LPSTR,int){
 wchar_t path[32768];
 if(!GetModuleFileNameW(nullptr,path,32768))return 1;
 std::wstring root(path);
 root.resize(root.find_last_of(L"\\"));
 auto engine=root+L"\\engine\\Godot.exe";
 std::wstring cmd=L"\""+engine+L"\" --path \""+root+L"\\world\" --maximized --rendering-driver ";
#ifdef COMPAT
 cmd+=L"d3d12";
#else
 cmd+=L"vulkan";
#endif
 STARTUPINFOW si={};si.cb=sizeof(si);
 PROCESS_INFORMATION info={};
 if(!CreateProcessW(engine.c_str(),cmd.data(),nullptr,nullptr,FALSE,0,nullptr,root.c_str(),&si,&info)){
  MessageBoxW(nullptr,L"Missing Godot engine. Extract the complete ZIP.",L"Rune Echoes",MB_ICONERROR);
  return 2;
 }
 CloseHandle(info.hThread);CloseHandle(info.hProcess);return 0;
}
