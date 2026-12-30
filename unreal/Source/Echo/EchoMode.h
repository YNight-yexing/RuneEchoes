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
    void Frame(const uint8* Bytes, int Size);
    FSocket* Link = nullptr;
    TArray<uint8> Buffer;
    TMap<int, class UInstancedStaticMeshComponent*> Scene;
    TMap<int, TArray<class UPoseableMeshComponent*>> Actors;
    TArray<FVector> Sockets;
    class USkyLightComponent* Ambient = nullptr;
    double LastPacket = 0;
    int LightFrame = 0;
    TArray<class UPointLightComponent*> Lamps;
    class ACameraActor* Eye = nullptr;
    class UStaticMeshComponent* Sword = nullptr;
    UPROPERTY() TObjectPtr<UTexture2D> Overlay;
    bool Capture = false;
    int LookSerial = 0;
    TArray<FVector> PendingLook;
    FRotator BaseView;
    double Gain = .0022;
};
