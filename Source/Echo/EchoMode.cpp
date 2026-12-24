#include "EchoMode.h"
#include "Materials/MaterialInterface.h"
#include "Camera/CameraActor.h"
#include "Camera/CameraComponent.h"
#include "Engine/Canvas.h"
#include "Engine/World.h"
#include "Engine/StaticMesh.h"
#include "Engine/Texture2D.h"
#include "Components/InstancedStaticMeshComponent.h"
#include "Components/DirectionalLightComponent.h"
#include "Components/ExponentialHeightFogComponent.h"
#include "Components/PointLightComponent.h"
#include "Engine/GameViewportClient.h"
#include "Sockets.h"
#include "SocketSubsystem.h"
#include "IPAddress.h"
#include "Misc/Compression.h"
#include "GameFramework/PlayerController.h"
#include "InputCoreTypes.h"
AEchoMode::AEchoMode(){DefaultPawnClass=nullptr;HUDClass=AEchoHUD::StaticClass();}
void AEchoHUD::BeginPlay(){
 Super::BeginPlay();
 Eye=GetWorld()->SpawnActor<ACameraActor>();
 Eye->GetCameraComponent()->bConstrainAspectRatio=false;
 Eye->GetCameraComponent()->SetFieldOfView(92);
 PlayerOwner->bAutoManageActiveCameraTarget=false;
 PlayerOwner->SetViewTarget(Eye);
 if(PlayerOwner->PlayerInput)PlayerOwner->SetInputMode(FInputModeGameAndUI().SetHideCursorDuringCapture(false));
 PlayerOwner->bShowMouseCursor=true;
 auto Sun=NewObject<UDirectionalLightComponent>(Eye);
 Sun->SetMobility(EComponentMobility::Movable);Sun->SetIntensity(3.4);Sun->SetLightColor(FLinearColor(.41,.6,1));
 Sun->SetWorldRotation(FRotator(-64,32,0));Sun->RegisterComponent();
 auto Fog=NewObject<UExponentialHeightFogComponent>(Eye);
 Fog->SetFogDensity(.042);Fog->SetFogInscatteringColor(FLinearColor(.048,.098,.18));Fog->SetVolumetricFog(true);Fog->RegisterComponent();
 for(int i=0;i<9;i++){
  auto L=NewObject<UPointLightComponent>(Eye);
  L->SetMobility(EComponentMobility::Movable);L->SetCastShadows(i>0&&i<3);
  L->SetIntensity(i?78000:28000);L->SetAttenuationRadius(i?1020:780);
  L->SetLightColor(i?FLinearColor(1,.38,.1):FLinearColor(.44,.66,1));L->RegisterComponent();Lamps.Add(L);
 }
 auto Sub=ISocketSubsystem::Get(PLATFORM_SOCKETSUBSYSTEM);
 auto Addr=Sub->CreateInternetAddr();Addr->SetLoopbackAddress();Addr->SetPort(39414);
 Link=Sub->CreateSocket(NAME_Stream,TEXT("Java"),false);
 if(!Link->Connect(*Addr)){UE_LOG(LogTemp,Error,TEXT("Java core offline"));return;}
 Link->SetNoDelay(true);Link->SetNonBlocking(true);
 Overlay=UTexture2D::CreateTransient(1280,720,PF_B8G8R8A8);Overlay->UpdateResource();
}
void AEchoHUD::EndPlay(const EEndPlayReason::Type Reason){
 if(Link){Link->Close();ISocketSubsystem::Get(PLATFORM_SOCKETSUBSYSTEM)->DestroySocket(Link);Link=nullptr;}
 Super::EndPlay(Reason);
}
void AEchoHUD::Send(FString Line){
 FTCHARToUTF8 S(*(Line+TEXT("\n")));int Sent;Link->Send((const uint8*)S.Get(),S.Length(),Sent);
}
void AEchoHUD::Frame(const uint8* Bytes,int Size){
 if(Size<32)return;
 auto I=(const int32*)Bytes;auto F=(const float*)Bytes;
 if(I[7]<0||I[7]>(Size-32)/40)return;
 if(Capture!=bool(I[0])){
  Capture=I[0]!=0;PlayerOwner->bShowMouseCursor=!Capture;
  if(Capture)PlayerOwner->SetInputMode(FInputModeGameOnly());
  else if(PlayerOwner->PlayerInput)PlayerOwner->SetInputMode(FInputModeGameAndUI().SetHideCursorDuringCapture(false));
 }
 const double deg=180./PI;
 FVector Origin(F[2]*600,F[3]*600,F[4]*600);
 Eye->SetActorLocationAndRotation(Origin,FRotator(F[6]*deg,F[5]*deg,0));
 Lamps[0]->SetWorldLocation(Origin);
 if(I[1])for(auto& Pair:Scene)Pair.Value->ClearInstances();
 TMap<int,TArray<FTransform>> Updates;
 for(int j=0;j<I[7];j++){
  int offset=8+j*10,id=I[offset],key=FMath::Abs(id);
  auto V=F+offset+1;
  auto& C=Scene.FindOrAdd(id);
  if(!C){
   FString Path=key>=1000?TEXT("/Engine/BasicShapes/Cube.Cube"):FString::Printf(TEXT("/Game/Relics/R%d/R%d/StaticMeshes/R%d.R%d"),key,key,key,key);
   auto M=LoadObject<UStaticMesh>(nullptr,*Path);if(!M){Scene.Remove(id);continue;}
   C=NewObject<UInstancedStaticMeshComponent>(Eye);
   C->SetMobility(EComponentMobility::Movable);C->SetStaticMesh(M);
   if(key>=1000){const TCHAR* MaterialPath= key==1002 ? TEXT("/Game/Relics/R1/R1/Materials/M_Stone_Mortar") : key==1000 ? TEXT("/Game/Relics/R73/R73/Materials/M_ColdGlow") : TEXT("/Game/Relics/R53/R53/Materials/amber_core"); C->SetMaterial(0,LoadObject<UMaterialInterface>(nullptr,MaterialPath));}
   C->SetCollisionEnabled(ECollisionEnabled::NoCollision);C->SetCanEverAffectNavigation(false);
   C->SetCastShadow(key!=17&&key!=18&&(key<1000||key==1002));C->SetCullDistances(9500,12500);C->RegisterComponent();
  }
  auto Bounds=C->GetStaticMesh()->GetBounds();
  FVector Scale=FVector(V[3],V[4],V[5])*300/Bounds.BoxExtent.ComponentMax(FVector(.01));
  FRotator Rot(V[7]*deg,V[6]*deg,V[8]*deg);
  FVector P=FVector(V[0],V[1],V[2])*600-Rot.RotateVector(Scale*Bounds.Origin);
  Updates.FindOrAdd(id).Emplace(Rot,P,Scale);
 }
 for(auto& Pair:Scene){
  auto C=Pair.Value;auto U=Updates.Find(Pair.Key);
  if(!U){if(Pair.Key<0&&C->GetInstanceCount())C->ClearInstances();continue;}
  if(C->GetInstanceCount()==U->Num())C->BatchUpdateInstancesTransforms(0,*U,false,true,true);
  else{C->ClearInstances();C->AddInstances(*U,false,false,false);}
 }
 if(auto L=Scene.FindRef(10)){
  TArray<FVector> Points;
  for(int j=0;j<L->GetInstanceCount();j++){FTransform T;L->GetInstanceTransform(j,T);auto P=T.GetLocation();if((P-Origin).SizeSquared()<16000000)Points.Add(P);}
  Points.Sort([Origin](FVector A,FVector B){return (A-Origin).SizeSquared()<(B-Origin).SizeSquared();});
  for(int j=1;j<Lamps.Num();j++){Lamps[j]->SetVisibility(j<=Points.Num());if(j<=Points.Num())Lamps[j]->SetWorldLocation(Points[j-1]+FVector(0,0,-110));}
 }
 int Start=32+I[7]*40;
 if(Size>Start){
  constexpr int N=1280*720*4;
  uint8* Pixels=(uint8*)FMemory::Malloc(N);
  if(FCompression::UncompressMemory(NAME_Zlib,Pixels,N,Bytes+Start,Size-Start)){
   static FUpdateTextureRegion2D Region(0,0,0,0,1280,720);
   Overlay->UpdateTextureRegions(0,1,&Region,5120,4,Pixels,[](uint8* P,const FUpdateTextureRegion2D*){FMemory::Free(P);});
  }else FMemory::Free(Pixels);
 }
}
void AEchoHUD::DrawHUD(){
 if(!Overlay||!Link)return;
 static bool bReady=false;
 if(!bReady&&PlayerOwner->PlayerInput){PlayerOwner->SetInputMode(FInputModeGameAndUI().SetHideCursorDuringCapture(false));bReady=true;}
 if(!GetWorld()->GetGameViewport()->Viewport->HasFocus()&&Capture&&!FParse::Param(FCommandLine::Get(),TEXT("EchoTest")))Send(TEXT("6 0"));
 if(PlayerOwner->WasInputKeyJustPressed(EKeys::F11))PlayerOwner->ConsoleCommand(TEXT("TOGGLEFULLSCREEN"));
 if(PlayerOwner->WasInputKeyJustPressed(EKeys::F3))PlayerOwner->ConsoleCommand(TEXT("stat fps"));
 if(Link->GetConnectionState()==SCS_ConnectionError){FPlatformMisc::RequestExit(false);return;}
 static const TMap<FKey,int> Keys={{EKeys::W,87},{EKeys::A,65},{EKeys::S,83},{EKeys::D,68},{EKeys::F,70},{EKeys::H,72},{EKeys::M,77},{EKeys::B,66},{EKeys::R,82},{EKeys::LeftShift,16},{EKeys::Escape,27},{EKeys::Up,38},{EKeys::Down,40},{EKeys::Left,37},{EKeys::Right,39},{EKeys::Enter,10},{EKeys::F8,119}};
 for(auto K:Keys){
  if(PlayerOwner->WasInputKeyJustPressed(K.Key))Send(FString::Printf(TEXT("1 %d"),K.Value));
  if(PlayerOwner->WasInputKeyJustReleased(K.Key))Send(FString::Printf(TEXT("2 %d"),K.Value));
 }
 float X=0,Y=0;
 if(Capture){PlayerOwner->GetInputMouseDelta(X,Y);if(X||Y)Send(FString::Printf(TEXT("3 %d %d"),int(X),int(-Y)));}
 else if(PlayerOwner->GetMousePosition(X,Y)){X*=1280.f/Canvas->SizeX;Y*=720.f/Canvas->SizeY;Send(FString::Printf(TEXT("4 %d %d"),int(X),int(Y)));}
 if(PlayerOwner->WasInputKeyJustPressed(EKeys::LeftMouseButton))Send(FString::Printf(TEXT("5 %d %d"),int(X),int(Y)));
 uint32 Pending;
 while(Buffer.Num()<12000000&&Link->HasPendingData(Pending)){
  int Got=0,At=Buffer.Num(),Len=FMath::Min(int(Pending),6000000);Buffer.AddUninitialized(Len);
  Link->Recv(Buffer.GetData()+At,Len,Got);Buffer.SetNum(At+Got,EAllowShrinking::No);if(!Got)break;
 }
 int At=0;
 while(Buffer.Num()-At>=4){
  int Len;FMemory::Memcpy(&Len,Buffer.GetData()+At,4);
  if(Len<32||Len>6000000||Buffer.Num()-At<Len+4)break;
  if(Buffer.Num()-At<Len+8||Len>32+40*((const int*)(Buffer.GetData()+At))[8]||Buffer[At+8])Frame(Buffer.GetData()+At+4,Len);
  At+=Len+4;
 }
 if(At)Buffer.RemoveAt(0,At,EAllowShrinking::No);
 
#if !UE_BUILD_SHIPPING
 if(FParse::Param(FCommandLine::Get(),TEXT("EchoTest"))){
  static int FrameIndex=0;
  if(++FrameIndex==410)FScreenshotRequest::RequestScreenshot(true);
 }
#endif
 DrawTexture(Overlay,0,0,Canvas->SizeX,Canvas->SizeY,0,0,1,1);
}




