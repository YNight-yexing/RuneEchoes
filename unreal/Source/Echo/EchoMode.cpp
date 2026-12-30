#include "EchoMode.h"
#include "Misc/FileHelper.h"
#include "Components/StaticMeshComponent.h"
#include "Components/PoseableMeshComponent.h"
#include "Engine/SkeletalMesh.h"
#include "Components/SkyLightComponent.h"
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
AEchoMode::AEchoMode() {
    DefaultPawnClass = nullptr;
    HUDClass = AEchoHUD::StaticClass();
}
void AEchoHUD::BeginPlay() {
    Super::BeginPlay();
    Eye = GetWorld()->SpawnActor<ACameraActor>();
    Eye->GetCameraComponent()->bConstrainAspectRatio = false;
    Eye->GetCameraComponent()->SetFieldOfView(92);
    PlayerOwner->bAutoManageActiveCameraTarget = false;
    PlayerOwner->SetViewTarget(Eye);

    PlayerOwner->bShowMouseCursor = true;
    auto Sun = NewObject<UDirectionalLightComponent>(Eye);
    Sun->SetDynamicShadowDistanceMovableLight(5400);
    Sun->SetMobility(EComponentMobility::Movable);
    Sun->SetIntensity(3.4);
    Sun->SetLightColor(FLinearColor(.41, .6, 1));
    Sun->SetWorldRotation(FRotator(-64, 32, 0));
    Sun->RegisterComponent();
    auto Fog = NewObject<UExponentialHeightFogComponent>(Eye);
    Fog->SetFogDensity(.042);
    Fog->SetFogInscatteringColor(FLinearColor(.048, .098, .18));
    Fog->SetVolumetricFog(true);
    Fog->RegisterComponent();
    Ambient = NewObject<USkyLightComponent>(Eye);
    Ambient->SetMobility(EComponentMobility::Movable);
    Ambient->SetLowerHemisphereColor(FLinearColor(.055f, .073f, .107f));
    Ambient->SkyDistanceThreshold = 1200;
    Ambient->SetIntensity(1.9f);
    Ambient->SetCastShadows(false);
    Ambient->SetWorldLocation(FVector(0, 0, 2500));
    Ambient->RegisterComponent();
    LastPacket = FPlatformTime::Seconds();
    auto Sub = ISocketSubsystem::Get(PLATFORM_SOCKETSUBSYSTEM);
    auto Addr = Sub->CreateInternetAddr();
    Addr->SetLoopbackAddress();
    Addr->SetPort(39414);
    Link = Sub->CreateSocket(NAME_Stream, TEXT("Java"), false);
    if (!Link->Connect(*Addr)) {
        UE_LOG(LogTemp, Error, TEXT("Java core offline"));
        return;
    }
    Link->SetNoDelay(true);
    Link->SetNonBlocking(true);
    Overlay = UTexture2D::CreateTransient(2560, 1440, PF_B8G8R8A8);
    Overlay->UpdateResource();
}
void AEchoHUD::EndPlay(const EEndPlayReason::Type Reason) {
    if (Link) {
        Link->Close();
        ISocketSubsystem::Get(PLATFORM_SOCKETSUBSYSTEM)->DestroySocket(Link);
        Link = nullptr;
    }
    Super::EndPlay(Reason);
}
void AEchoHUD::Send(FString Line) {
    FTCHARToUTF8 S(*(Line + TEXT("\n")));
    int Sent;
    Link->Send((const uint8*)S.Get(), S.Length(), Sent);
}
void AEchoHUD::Frame(const uint8* Bytes, int Size) {
    if (Size < 32)
        return;
    auto I = (const int32*)Bytes;
    auto F = (const float*)Bytes;
    if (I[7] < 0 || I[7] > (Size - 32) / 40)
        return;
    if (Capture != bool(I[0])) {
        Capture = I[0] != 0;
        PlayerOwner->bShowMouseCursor = !Capture;
        PendingLook.Reset();
        if (Capture) {
            PlayerOwner->SetInputMode(FInputModeGameOnly().SetConsumeCaptureMouseDown(false));
            auto View = GetWorld()->GetGameViewport();
            View->SetMouseCaptureMode(EMouseCaptureMode::CapturePermanently_IncludingInitialMouseDown);
            View->SetMouseLockMode(EMouseLockMode::LockAlways);
            View->SetHideCursorDuringCapture(true);
        } else if (PlayerOwner->PlayerInput) {
            GetWorld()->GetGameViewport()->SetMouseLockMode(EMouseLockMode::DoNotLock);
            PlayerOwner->SetInputMode(FInputModeGameAndUI()
                                              .SetLockMouseToViewportBehavior(EMouseLockMode::DoNotLock)
                                              .SetHideCursorDuringCapture(false));
        }
    }
    const double deg = 180. / PI;
    FVector Origin(F[2] * 600, F[3] * 600, F[4] * 600);
    BaseView = FRotator(F[6] * deg, F[5] * deg, 0);
    Gain = (I[1] >> 2 & 2047) * .000022;
    int Ack = int(uint32(I[1]) >> 13);
    PendingLook.RemoveAll([Ack](const FVector& V) { return ((Ack - int(V.Z)) & 524287) < 262144; });
    Eye->SetActorLocationAndRotation(Origin, BaseView);
    if (I[1] & 1) {
        Sockets.Reset();
        LightFrame = 0;
    }
    bool ShowSword = false;
    TMap<int, int> Used;
    if (I[1] & 2)
        PlayerOwner->ConsoleCommand(TEXT("TOGGLEFULLSCREEN"));
    if (I[1] & 1)
        for (auto& Pair : Scene)
            Pair.Value->ClearInstances();
    TMap<int, TArray<FTransform>> Updates;
    for (int j = 0; j < I[7]; j++) {
        int offset = 8 + j * 10, id = I[offset], key = FMath::Abs(id);
        auto V = F + offset + 1;
        if (id == 1003) {
            Sockets.Add(FVector(V[0], V[1], V[2]) * 600);
            continue;
        }
        if (id == -2001) {
            if (!Sword) {
                auto Mesh = LoadObject<UStaticMesh>(
                        nullptr, TEXT("/Game/RelicSword/Meshes/SM_RelicSword.SM_RelicSword"));
                if (!Mesh)
                    continue;
                Sword = NewObject<UStaticMeshComponent>(Eye);
                Sword->SetupAttachment(Eye->GetCameraComponent());
                Sword->SetStaticMesh(Mesh);
                Sword->SetCollisionEnabled(ECollisionEnabled::NoCollision);
                Sword->SetCastShadow(false);
                Sword->SetCanEverAffectNavigation(false);
                Sword->RegisterComponent();
            }
            ShowSword = true;
            const double Cut = V[0];
#if !UE_BUILD_SHIPPING
            if (FParse::Param(FCommandLine::Get(), TEXT("SwordTest"))) {
                static bool Captured = false;
                if (!Captured && Cut > .68) {
                    Captured = true;
                    FScreenshotRequest::RequestScreenshot(true);
                }
            }
#endif
            const FQuat R = FQuat(FVector::ForwardVector, .20 + 1.65 * Cut) *
                            FQuat(FVector::RightVector, .24 + .4 * Cut) *
                            FRotator(0, -67, 180).Quaternion();
            const auto B = Sword->GetStaticMesh()->GetBounds();
            const FVector Pivot = B.Origin + FVector(0, 0, B.BoxExtent.Z * .64);
            const double Scale = 13. / B.BoxExtent.Z;
            const FVector Grip = FVector(40 + 4 * Cut, 19 - 19 * Cut, -18 + 11 * Cut) * (2. / 3.);
            Sword->SetRelativeTransform(
                    FTransform(R, Grip - R.RotateVector(Pivot * Scale), FVector(Scale)));
            continue;
        }
        if (id == -28) {
            FVector Pos = FVector(V[0], V[1], V[2]) * 600;
            if (FVector::DistSquared(Origin, Pos) > 6000. * 6000.)
                continue;
            auto& Pool = Actors.FindOrAdd(key);
            int Index = Used.FindOrAdd(key)++;
            if (Index >= Pool.Num()) {
                FString File = FString::Printf(
                        TEXT("/Game/Original/Rig/Body%d/SkeletalMeshes/Body%d.Body%d"), key, key, key);
                auto Rig = LoadObject<USkeletalMesh>(nullptr, *File);
                if (!Rig) {
                    Used[key]--;
                    continue;
                }
                auto Body = NewObject<UPoseableMeshComponent>(Eye);
                Body->SetSkinnedAssetAndUpdate(Rig);
                Body->SetCollisionEnabled(ECollisionEnabled::NoCollision);
                Body->SetCastShadow(key == 28);
                Body->RegisterComponent();
                Pool.Add(Body);
            }
            auto Body = Pool[Index];
            Body->SetVisibility(true);
            FVector Ext = Body->GetSkinnedAsset()->GetBounds().BoxExtent.ComponentMax(FVector(.01));
            Body->SetWorldTransform(FTransform(FRotator(V[7] * deg, V[6] * deg, V[8] * deg), Pos,
                                               FVector(V[3], V[4], V[5]) * 300 / Ext));
            auto Bend = [Body](FName Bone, double Angle) {
                Body->ResetBoneTransformByName(Bone);
                auto T = Body->GetBoneTransformByName(Bone, EBoneSpaces::ComponentSpace);
                T.SetRotation(FQuat(FVector::ForwardVector, Angle) * T.GetRotation());
                Body->SetBoneTransformByName(Bone, T, EBoneSpaces::ComponentSpace);
            };
            {
                double Beat = FMath::Sin(GetWorld()->GetTimeSeconds() * 4 + Index);
                Bend(TEXT("Spine"), Beat * .05 + V[7] * .3);
                Bend(TEXT("Head"), -.06 * Beat);
                Bend(TEXT("LeftArm"), .17 * Beat + V[7] * 1.6);
                Bend(TEXT("LeftElbow"), -.22 + V[7] * 1.2);
                Bend(TEXT("RightArm"), -.15 * Beat);
                Bend(TEXT("RightElbow"), .16 + .09 * Beat);
            }
            continue;
        }
        auto& C = Scene.FindOrAdd(id);
        if (!C) {
            FString Path = id == -78 ? TEXT("/Engine/BasicShapes/Sphere.Sphere")
                           : key >= 1000
                                   ? TEXT("/Engine/BasicShapes/Cube.Cube")
                                   : FString::Printf(TEXT("/Game/Original/R%d/R%d/StaticMeshes/R%d.R%d"),
                                                     key, key, key, key);
            auto M = LoadObject<UStaticMesh>(nullptr, *Path);
            if (!M) {
                Scene.Remove(id);
                continue;
            }
            C = NewObject<UInstancedStaticMeshComponent>(Eye);
            C->SetMobility(EComponentMobility::Movable);
            C->SetStaticMesh(M);
            if (id == -78)
                C->SetMaterial(0, LoadObject<UMaterialInterface>(
                                          nullptr, TEXT("/Game/Original/Nocturne/Night.Night")));
            if (id == 84)
                C->SetMaterial(0, LoadObject<UMaterialInterface>(
                                          nullptr, TEXT("/Game/Original/Nocturne/Tide.Tide")));
            if (id == -80)
                C->SetMaterial(0, LoadObject<UMaterialInterface>(
                                          nullptr, TEXT("/Game/Original/Nocturne/Range.Range")));
            if (key >= 1000) {
                const TCHAR* MaterialPath =
                        key == 1004   ? TEXT("/Game/Original/Nocturne/LiftGold.LiftGold")
                        : key == 1002 ? TEXT("/Game/Original/R1/R1/Materials/M_Stone_Mortar")
                        : key == 1000 ? TEXT("/Game/Original/Nocturne/Violet.Violet")
                                      : TEXT("/Game/Original/R53/R53/Materials/amber_core");
                C->SetMaterial(0, LoadObject<UMaterialInterface>(nullptr, MaterialPath));
            }
            C->SetCollisionEnabled(ECollisionEnabled::NoCollision);
            C->SetCanEverAffectNavigation(false);
            C->bDisallowNanite = (key > 4);
            C->SetCastShadow((key != 4 && key != 1 && key < 78) || key == 1002);
            if (key == 5 || key == 7 || key == 8)
                C->SetCullDistances(11500, 16500);
            C->RegisterComponent();
        }
        auto Bounds = C->GetStaticMesh()->GetBounds();
        FVector Scale = FVector(V[3], V[4], V[5]) * 300 / Bounds.BoxExtent.ComponentMax(FVector(.01));
        FRotator Rot(V[7] * deg, V[6] * deg, V[8] * deg);
        FVector P = FVector(V[0], V[1], V[2]) * 600 - Rot.RotateVector(Scale * Bounds.Origin);
        Updates.FindOrAdd(id).Emplace(Rot, P, Scale);
    }
    if (Sword)
        Sword->SetVisibility(ShowSword);
    for (auto& Pair : Scene) {
        auto C = Pair.Value;
        auto U = Updates.Find(Pair.Key);
        if (!U) {
            if (Pair.Key < 0 && C->GetInstanceCount())
                C->ClearInstances();
            continue;
        }
        if (C->GetInstanceCount() == U->Num())
            C->BatchUpdateInstancesTransforms(0, *U, false, true, true);
        else {
            C->ClearInstances();
            C->AddInstances(*U, false, false, false);
        }
    }
    for (auto& Pair : Actors)
        for (int j = Used.FindRef(Pair.Key); j < Pair.Value.Num(); j++)
            Pair.Value[j]->SetVisibility(false);
    if (LightFrame == 8) {
        Ambient->SetWorldLocation(Origin + FVector(0, 0, 1350));
        Ambient->RecaptureSky();
    }
    LightFrame++;
    if (I[1] & 1) {
        while (Lamps.Num() < Sockets.Num()) {
            auto L = NewObject<UPointLightComponent>(Eye);
            L->SetMobility(EComponentMobility::Movable);
            L->SetCastShadows(false);
            L->SetIntensityUnits(ELightUnits::Lumens);
            L->SetIntensity(940.f);
            L->SetAttenuationRadius(940);
            L->SetSourceRadius(9);
            L->SetSoftSourceRadius(16);
            L->SetLightColor(FLinearColor(1.f, .42f, .14f));
            L->SetVisibility(false);
            L->MaxDrawDistance = 15900;
            L->MaxDistanceFadeRange = 4200;
            L->RegisterComponent();
            Lamps.Add(L);
        }

        for (int j = 0; j < Lamps.Num(); j++) {
            if (Sockets.IsValidIndex(j))
                Lamps[j]->SetWorldLocation(Sockets[j]);
            Lamps[j]->SetVisibility(Sockets.IsValidIndex(j));
        }
    }
    int Start = 32 + I[7] * 40;
    if (Size > Start + 16) {
        int D[4];
        FMemory::Memcpy(D, Bytes + Start, 16);
        Start += 16;
        if (D[0] < 0 || D[1] < 0 || D[2] <= 0 || D[3] <= 0 || D[0] > 2560 - D[2] || D[1] > 1440 - D[3])
            return;
        int N = D[2] * D[3] * 4;
        uint8* Pixels = (uint8*)FMemory::Malloc(N);
        if (FCompression::UncompressMemory(NAME_Zlib, Pixels, N, Bytes + Start, Size - Start)) {
            auto Region = new FUpdateTextureRegion2D(D[0], D[1], 0, 0, D[2], D[3]);
            Overlay->UpdateTextureRegions(0, 1, Region, D[2] * 4, 4, Pixels,
                                          [](uint8* P, const FUpdateTextureRegion2D* R) {
                                              FMemory::Free(P);
                                              delete R;
                                          });
        } else
            FMemory::Free(Pixels);
    }
}
void AEchoHUD::DrawHUD() {
    if (!Overlay || !Link || !PlayerOwner->PlayerInput)
        return;
    static bool bReady = false;
    if (!bReady && PlayerOwner->PlayerInput) {
        PlayerOwner->SetInputMode(FInputModeGameAndUI().SetHideCursorDuringCapture(false));
        bReady = true;
    }
    if (!GetWorld()->GetGameViewport()->Viewport->HasFocus() && Capture &&
        !FParse::Param(FCommandLine::Get(), TEXT("EchoTest")))
        Send(TEXT("6 0"));
    if (PlayerOwner->WasInputKeyJustPressed(EKeys::F11))
        Send(TEXT("1 122"));
    if (PlayerOwner->WasInputKeyJustReleased(EKeys::F11))
        Send(TEXT("2 122"));
    if (PlayerOwner->WasInputKeyJustPressed(EKeys::F3))
        PlayerOwner->ConsoleCommand(TEXT("stat fps"));
    if (FPlatformTime::Seconds() - LastPacket > 60 ||
        Link->GetConnectionState() == SCS_ConnectionError) {
        FPlatformMisc::RequestExit(false);
        return;
    }
    static const TMap<FKey, int> Keys = {
            {EKeys::W, 87},         {EKeys::A, 65},      {EKeys::S, 83},
            {EKeys::D, 68},         {EKeys::F, 70},      {EKeys::H, 72},
            {EKeys::M, 77},         {EKeys::B, 66},      {EKeys::R, 82},
            {EKeys::LeftShift, 16}, {EKeys::Escape, 27}, {EKeys::NumPadEight, 104},
            {EKeys::NumPadTwo, 98}, {EKeys::Up, 38},     {EKeys::Down, 40},
            {EKeys::Left, 37},      {EKeys::Right, 39},  {EKeys::Enter, 10}};
    for (auto K : Keys) {
        if (PlayerOwner->WasInputKeyJustPressed(K.Key))
            Send(FString::Printf(TEXT("1 %d"), K.Value));
        if (PlayerOwner->WasInputKeyJustReleased(K.Key))
            Send(FString::Printf(TEXT("2 %d"), K.Value));
    }
    float X = 0, Y = 0;
    if (Capture) {
        PlayerOwner->GetInputMouseDelta(X, Y);
        if (X || Y) {
            LookSerial = (LookSerial + 1) & 524287;
            Send(FString::Printf(TEXT("3 %.7f %.7f %d"), X, -Y, LookSerial));
            if (PendingLook.Num() < 128)
                PendingLook.Add(FVector(X, Y, LookSerial));
        }
    } else if (PlayerOwner->GetMousePosition(X, Y)) {
        X *= 1280.f / Canvas->SizeX;
        Y *= 720.f / Canvas->SizeY;
        Send(FString::Printf(TEXT("4 %d %d"), int(X), int(Y)));
    }
    if (PlayerOwner->WasInputKeyJustPressed(EKeys::LeftMouseButton))
        Send(FString::Printf(TEXT("5 %d %d"), int(X), int(Y)));
    if (PlayerOwner->WasInputKeyJustReleased(EKeys::LeftMouseButton))
        Send(TEXT("7 0"));
    uint32 Pending;
    while (Buffer.Num() < 48000000 && Link->HasPendingData(Pending)) {
        int Got = 0, At = Buffer.Num(), Len = FMath::Min(int(Pending), 24000000);
        Buffer.AddUninitialized(Len);
        Link->Recv(Buffer.GetData() + At, Len, Got);
        if (Got)
            LastPacket = FPlatformTime::Seconds();
        Buffer.SetNum(At + Got, EAllowShrinking::No);
        if (!Got)
            break;
    }
    int At = 0;
    while (Buffer.Num() - At >= 4) {
        int Len;
        FMemory::Memcpy(&Len, Buffer.GetData() + At, 4);
        if (Len < 32 || Len > 24000000 || Buffer.Num() - At < Len + 4)
            break;
        if (Buffer.Num() - At < Len + 8 || Len > 32 + 40 * ((const int*)(Buffer.GetData() + At))[8] ||
            (Buffer[At + 8] & 3))
            Frame(Buffer.GetData() + At + 4, Len);
        At += Len + 4;
    }
    if (At)
        Buffer.RemoveAt(0, At, EAllowShrinking::No);

    if (FParse::Param(FCommandLine::Get(), TEXT("EchoBench"))) {
        static TArray<double> Samples;
        static int Index = 0;
        static double Last = 0;
        double Wall = FPlatformTime::Seconds();
        if (++Index > 900 && Index <= 2700)
            Samples.Add((Wall - Last) * 1000.);
        Last = Wall;
        if (Index == 2701) {
            FString Report = FString::Printf(TEXT("%d x %d\n"), Canvas->SizeX, Canvas->SizeY);
            for (double Ms : Samples)
                Report += FString::Printf(TEXT("FrameMs %.3f\n"), Ms);
            FFileHelper::SaveStringToFile(Report, *(FPaths::ProjectDir() / TEXT("FrameTimes.log")));
        }
    }
#if !UE_BUILD_SHIPPING
    if (FParse::Param(FCommandLine::Get(), TEXT("EchoTest"))) {
        static int FrameIndex = 0;
        static double Prev = 0;
        double Now = FPlatformTime::Seconds();
        if (++FrameIndex > 900 && FrameIndex <= 2700)
            UE_LOG(LogTemp, Display, TEXT("FrameMs %.3f"), (Now - Prev) * 1000.);
        Prev = Now;
        if (FParse::Param(FCommandLine::Get(), TEXT("SwordTest"))) {
            if (FrameIndex == 550)
                FScreenshotRequest::RequestScreenshot(true);
            if (FrameIndex == 630)
                Send(TEXT("5 640 360"));
        }
        if (FrameIndex == 2705)
            FScreenshotRequest::RequestScreenshot(true);
    }
#endif
    if (Capture) {
        FRotator Predicted = BaseView;
        for (auto V : PendingLook) {
            Predicted.Yaw += FMath::RadiansToDegrees(Gain * V.X);
            Predicted.Pitch =
                    FMath::Clamp(Predicted.Pitch + FMath::RadiansToDegrees(Gain * V.Y),
                                 FMath::RadiansToDegrees(-1.32), FMath::RadiansToDegrees(1.48));
        }
        Eye->SetActorRotation(Predicted);
    }
    DrawTexture(Overlay, 0, 0, Canvas->SizeX, Canvas->SizeY, 0, 0, 1, 1);
}
