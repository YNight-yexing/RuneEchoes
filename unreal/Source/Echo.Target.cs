using UnrealBuildTool;
public class EchoTarget : TargetRules {
    public EchoTarget(TargetInfo t) : base(t) {
        Type = TargetType.Game;
        DefaultBuildSettings = BuildSettingsVersion.Latest;
        ExtraModuleNames.Add("Echo");
    }
}
