using UnrealBuildTool;
public class EchoEditorTarget : TargetRules {
    public EchoEditorTarget(TargetInfo t) : base(t) {
        Type = TargetType.Editor;
        DefaultBuildSettings = BuildSettingsVersion.Latest;
        ExtraModuleNames.Add("Echo");
    }
}
