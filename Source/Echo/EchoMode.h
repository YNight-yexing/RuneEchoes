#pragma once
#include "CoreMinimal.h"
#include "GameFramework/GameModeBase.h"
#include "GameFramework/HUD.h"
#include "EchoMode.generated.h"
UCLASS()
class AEchoMode : public AGameModeBase {
 GENERATED_BODY()
public:
 AEchoMode();
};
UCLASS()
class AEchoHUD : public AHUD {
 GENERATED_BODY()
public:
 void BeginPlay() override;
 void DrawHUD() override;
 void EndPlay(const EEndPlayReason::Type Reason) override;
 void Send(FString Line);
 void Frame(const uint8* Bytes,int Size);
 FSocket* Link=nullptr;
 TArray<uint8> Buffer;
 TMap<int,class UInstancedStaticMeshComponent*> Scene;
 TMap<int,UStaticMesh*> Assets;
 TArray<class UPointLightComponent*> Lamps;
 class ACameraActor* Eye=nullptr;
 UPROPERTY() TObjectPtr<UTexture2D> Overlay;
 bool Capture=false;
};
