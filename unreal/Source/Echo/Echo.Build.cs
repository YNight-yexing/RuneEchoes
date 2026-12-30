using UnrealBuildTool;
public class Echo : ModuleRules {
    public Echo(ReadOnlyTargetRules t) : base(t) {
        PCHUsage = PCHUsageMode.UseExplicitOrSharedPCHs;
        PublicDependencyModuleNames.AddRange(new[] { "Core", "CoreUObject", "Engine", "Sockets",
                                                     "Networking", "InputCore", "RenderCore", "RHI" });
    }
}
