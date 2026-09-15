#!/usr/bin/env python3
"""生成 iOS App 的 Xcode 工程（project.pbxproj + 共享 scheme）。

为什么用生成器（而不是手写 pbxproj）：
- 本机（Windows）没有 macOS/Xcode，手写数百行 pbxproj 的交叉引用（UUID/构建阶段/依赖/包引用）
  一旦有笔误，只能在 CI 才暴露；生成器把"文件清单 → 工程"的映射固化，所有 UUID 由文件名确定性派生
  （可 diff、可复核），新增 .swift 后重跑即可。
- 生成物入库（CI 直接用它编译），脚本一并入库以便复核；CI 不运行本脚本。

用法：python ios/tools/generate_xcodeproj.py
"""

from __future__ import annotations

import hashlib
import pathlib

REPO = pathlib.Path(__file__).resolve().parents[2]
APP_ROOT = REPO / "ios" / "BookkeeperApp"
APP_SRC = APP_ROOT / "Bookkeeper"
TEST_SRC = APP_ROOT / "BookkeeperTests"
PROJECT_DIR = APP_ROOT / "Bookkeeper.xcodeproj"

APP_TARGET = "Bookkeeper"
TEST_TARGET = "BookkeeperTests"
BUNDLE_ID = "com.bookkeeper.app"
DEPLOYMENT_TARGET = "16.0"
SWIFT_VERSION = "5.0"

# 与 codemagic.yaml 的 IOS_PROJECT / IOS_SCHEME 保持一致
PACKAGE_RELATIVE_PATH = "../BookkeeperCore"
PACKAGE_PRODUCT = "BookkeeperCore"


def uid(*parts: str) -> str:
    """确定性 24 位十六进制标识（Xcode 只要求唯一且为十六进制）。"""
    digest = hashlib.md5("\x1f".join(parts).encode("utf-8")).hexdigest()
    return digest[:24].upper()


def swift_files(root: pathlib.Path) -> list[pathlib.Path]:
    return sorted(path for path in root.rglob("*.swift") if path.is_file())


def group_tree(files: list[pathlib.Path], base: pathlib.Path):
    """按目录层次返回 (groups, file_children)；groups = {相对目录: [(子目录名, 目录key), ...]}。"""
    groups: dict[str, dict] = {"": {"files": [], "dirs": []}}
    for path in files:
        rel = path.relative_to(base)
        parent = str(rel.parent).replace("\\", "/")
        if parent == ".":
            parent = ""
        groups.setdefault(parent, {"files": [], "dirs": []})
        groups[parent]["files"].append(path)
        parts = parent.split("/") if parent else []
        for depth in range(len(parts)):
            child = "/".join(parts[: depth + 1])
            parent_key = "/".join(parts[:depth])
            groups.setdefault(child, {"files": [], "dirs": []})
            entry = (parts[depth], child)
            if entry not in groups[parent_key]["dirs"]:
                groups[parent_key]["dirs"].append(entry)
    return groups


def build() -> tuple[str, str]:
    app_files = swift_files(APP_SRC)
    test_files = swift_files(TEST_SRC)
    if not app_files or not test_files:
        raise SystemExit("缺少源码：ios/BookkeeperApp/Bookkeeper 或 BookkeeperTests 下没有 .swift")

    app_groups = group_tree(app_files, APP_SRC)
    test_groups = group_tree(test_files, TEST_SRC)

    # ---- 顶层对象 id ----
    ids = {
        "project": uid("project"),
        "main_group": uid("group", "<main>"),
        "products_group": uid("group", "Products"),
        "app_group": uid("group", APP_TARGET),
        "test_group": uid("group", TEST_TARGET),
        "app_target": uid("target", APP_TARGET),
        "test_target": uid("target", TEST_TARGET),
        "app_product": uid("product", APP_TARGET),
        "test_product": uid("product", TEST_TARGET),
        "app_sources": uid("phase", APP_TARGET, "sources"),
        "app_frameworks": uid("phase", APP_TARGET, "frameworks"),
        "app_resources": uid("phase", APP_TARGET, "resources"),
        "test_sources": uid("phase", TEST_TARGET, "sources"),
        "test_frameworks": uid("phase", TEST_TARGET, "frameworks"),
        "test_resources": uid("phase", TEST_TARGET, "resources"),
        "project_configs": uid("configlist", "project"),
        "app_configs": uid("configlist", APP_TARGET),
        "test_configs": uid("configlist", TEST_TARGET),
        "project_debug": uid("config", "project", "Debug"),
        "project_release": uid("config", "project", "Release"),
        "app_debug": uid("config", APP_TARGET, "Debug"),
        "app_release": uid("config", APP_TARGET, "Release"),
        "test_debug": uid("config", TEST_TARGET, "Debug"),
        "test_release": uid("config", TEST_TARGET, "Release"),
        "local_package": uid("package", PACKAGE_PRODUCT),
        "package_product": uid("packageproduct", PACKAGE_PRODUCT),
        "target_dependency": uid("dependency", TEST_TARGET, APP_TARGET),
        "container_proxy": uid("proxy", TEST_TARGET, APP_TARGET),
    }

    # ---- 文件引用 / 构建文件 ----
    file_refs: dict[pathlib.Path, str] = {}
    build_files: dict[pathlib.Path, str] = {}
    for path in app_files + test_files:
        file_refs[path] = uid("fileref", str(path.relative_to(APP_ROOT)))
        build_files[path] = uid("buildfile", str(path.relative_to(APP_ROOT)))

    def pbx_file_ref(path: pathlib.Path) -> str:
        return (
            f"\t\t{file_refs[path]} /* {path.name} */ = {{isa = PBXFileReference; "
            f"lastKnownFileType = sourcecode.swift; path = {path.name}; sourceTree = \"<group>\"; }};"
        )

    def pbx_build_file(path: pathlib.Path) -> str:
        return (
            f"\t\t{build_files[path]} /* {path.name} in Sources */ = {{isa = PBXBuildFile; "
            f"fileRef = {file_refs[path]} /* {path.name} */; }};"
        )

    app_group_body = []
    for key in sorted(app_groups):
        group_id = ids["app_group"] if key == "" else uid("group", APP_TARGET, key)
        children = (
            [f"\t\t\t\t{uid('group', APP_TARGET, child)} /* {child_name} */," for child_name, child in sorted(app_groups[key]["dirs"])]
            + [f"\t\t\t\t{file_refs[p]} /* {p.name} */," for p in app_groups[key]["files"]]
        )
        display = APP_TARGET if key == "" else key.split("/")[-1]
        app_group_body.append(
            "\t\t%s /* %s */ = {\n\t\t\tisa = PBXGroup;\n\t\t\tchildren = (\n%s\n\t\t\t);\n"
            "\t\t\tpath = %s;\n\t\t\tsourceTree = \"<group>\";\n\t\t};"
            % (group_id, display, "\n".join(children), display)
        )

    test_group_body = []
    for key in sorted(test_groups):
        group_id = ids["test_group"] if key == "" else uid("group", TEST_TARGET, key)
        children = (
            [f"\t\t\t\t{uid('group', TEST_TARGET, child)} /* {child_name} */," for child_name, child in sorted(test_groups[key]["dirs"])]
            + [f"\t\t\t\t{file_refs[p]} /* {p.name} */," for p in test_groups[key]["files"]]
        )
        display = TEST_TARGET if key == "" else key.split("/")[-1]
        test_group_body.append(
            "\t\t%s /* %s */ = {\n\t\t\tisa = PBXGroup;\n\t\t\tchildren = (\n%s\n\t\t\t);\n"
            "\t\t\tpath = %s;\n\t\t\tsourceTree = \"<group>\";\n\t\t};"
            % (group_id, display, "\n".join(children), display)
        )

    app_sources_entries = "\n".join(
        f"\t\t\t\t{build_files[p]} /* {p.name} in Sources */," for p in app_files
    )
    test_sources_entries = "\n".join(
        f"\t\t\t\t{build_files[p]} /* {p.name} in Sources */," for p in test_files
    )

    pbxproj = f"""// !$*UTF8*$!
{{
	archiveVersion = 1;
	classes = {{
	}};
	objectVersion = 56;
	objects = {{

/* Begin PBXBuildFile section */
{chr(10).join(pbx_build_file(p) for p in app_files + test_files)}
/* End PBXBuildFile section */

/* Begin PBXContainerItemProxy section */
		{ids["container_proxy"]} /* PBXContainerItemProxy */ = {{
			isa = PBXContainerItemProxy;
			containerPortal = {ids["project"]} /* Project object */;
			proxyType = 1;
			remoteGlobalIDString = {ids["app_target"]};
			remoteInfo = {APP_TARGET};
		}};
/* End PBXContainerItemProxy section */

/* Begin PBXFileReference section */
{chr(10).join(pbx_file_ref(p) for p in app_files + test_files)}
		{ids["app_product"]} /* {APP_TARGET}.app */ = {{isa = PBXFileReference; explicitFileType = wrapper.application; includeInIndex = 0; path = {APP_TARGET}.app; sourceTree = BUILT_PRODUCTS_DIR; }};
		{ids["test_product"]} /* {TEST_TARGET}.xctest */ = {{isa = PBXFileReference; explicitFileType = wrapper.cfbundle; includeInIndex = 0; path = {TEST_TARGET}.xctest; sourceTree = BUILT_PRODUCTS_DIR; }};
/* End PBXFileReference section */

/* Begin PBXFrameworksBuildPhase section */
		{ids["app_frameworks"]} /* Frameworks */ = {{
			isa = PBXFrameworksBuildPhase;
			buildActionMask = 2147483647;
			files = (
			);
			runOnlyForDeploymentPostprocessing = 0;
		}};
		{ids["test_frameworks"]} /* Frameworks */ = {{
			isa = PBXFrameworksBuildPhase;
			buildActionMask = 2147483647;
			files = (
			);
			runOnlyForDeploymentPostprocessing = 0;
		}};
/* End PBXFrameworksBuildPhase section */

/* Begin PBXGroup section */
		{ids["main_group"]} = {{
			isa = PBXGroup;
			children = (
				{ids["app_group"]} /* {APP_TARGET} */,
				{ids["test_group"]} /* {TEST_TARGET} */,
				{ids["products_group"]} /* Products */,
			);
			sourceTree = "<group>";
		}};
		{ids["products_group"]} /* Products */ = {{
			isa = PBXGroup;
			children = (
				{ids["app_product"]} /* {APP_TARGET}.app */,
				{ids["test_product"]} /* {TEST_TARGET}.xctest */,
			);
			name = Products;
			sourceTree = "<group>";
		}};
{chr(10).join(app_group_body)}
{chr(10).join(test_group_body)}
/* End PBXGroup section */

/* Begin PBXNativeTarget section */
		{ids["app_target"]} /* {APP_TARGET} */ = {{
			isa = PBXNativeTarget;
			buildConfigurationList = {ids["app_configs"]} /* Build configuration list for PBXNativeTarget "{APP_TARGET}" */;
			buildPhases = (
				{ids["app_sources"]} /* Sources */,
				{ids["app_frameworks"]} /* Frameworks */,
				{ids["app_resources"]} /* Resources */,
			);
			buildRules = (
			);
			dependencies = (
			);
			name = {APP_TARGET};
			packageProductDependencies = (
				{ids["package_product"]} /* {PACKAGE_PRODUCT} */,
			);
			productName = {APP_TARGET};
			productReference = {ids["app_product"]} /* {APP_TARGET}.app */;
			productType = "com.apple.product-type.application";
		}};
		{ids["test_target"]} /* {TEST_TARGET} */ = {{
			isa = PBXNativeTarget;
			buildConfigurationList = {ids["test_configs"]} /* Build configuration list for PBXNativeTarget "{TEST_TARGET}" */;
			buildPhases = (
				{ids["test_sources"]} /* Sources */,
				{ids["test_frameworks"]} /* Frameworks */,
				{ids["test_resources"]} /* Resources */,
			);
			buildRules = (
			);
			dependencies = (
				{ids["target_dependency"]} /* PBXTargetDependency */,
			);
			name = {TEST_TARGET};
			productName = {TEST_TARGET};
			productReference = {ids["test_product"]} /* {TEST_TARGET}.xctest */;
			productType = "com.apple.product-type.bundle.unit-test";
		}};
/* End PBXNativeTarget section */

/* Begin PBXProject section */
		{ids["project"]} /* Project object */ = {{
			isa = PBXProject;
			attributes = {{
				BuildIndependentTargetsInParallel = 1;
				LastSwiftUpdateCheck = 1500;
				LastUpgradeCheck = 1500;
				TargetAttributes = {{
					{ids["app_target"]} = {{
						CreatedOnToolsVersion = 15.0;
					}};
					{ids["test_target"]} = {{
						CreatedOnToolsVersion = 15.0;
						TestTargetID = {ids["app_target"]};
					}};
				}};
			}};
			buildConfigurationList = {ids["project_configs"]} /* Build configuration list for PBXProject "Bookkeeper" */;
			compatibilityVersion = "Xcode 14.0";
			developmentRegion = en;
			hasScannedForEncodings = 0;
			knownRegions = (
				en,
				Base,
			);
			mainGroup = {ids["main_group"]};
			packageReferences = (
				{ids["local_package"]} /* XCLocalSwiftPackageReference "{PACKAGE_RELATIVE_PATH}" */,
			);
			productRefGroup = {ids["products_group"]} /* Products */;
			projectDirPath = "";
			projectRoot = "";
			targets = (
				{ids["app_target"]} /* {APP_TARGET} */,
				{ids["test_target"]} /* {TEST_TARGET} */,
			);
		}};
/* End PBXProject section */

/* Begin PBXResourcesBuildPhase section */
		{ids["app_resources"]} /* Resources */ = {{
			isa = PBXResourcesBuildPhase;
			buildActionMask = 2147483647;
			files = (
			);
			runOnlyForDeploymentPostprocessing = 0;
		}};
		{ids["test_resources"]} /* Resources */ = {{
			isa = PBXResourcesBuildPhase;
			buildActionMask = 2147483647;
			files = (
			);
			runOnlyForDeploymentPostprocessing = 0;
		}};
/* End PBXResourcesBuildPhase section */

/* Begin PBXSourcesBuildPhase section */
		{ids["app_sources"]} /* Sources */ = {{
			isa = PBXSourcesBuildPhase;
			buildActionMask = 2147483647;
			files = (
{app_sources_entries}
			);
			runOnlyForDeploymentPostprocessing = 0;
		}};
		{ids["test_sources"]} /* Sources */ = {{
			isa = PBXSourcesBuildPhase;
			buildActionMask = 2147483647;
			files = (
{test_sources_entries}
			);
			runOnlyForDeploymentPostprocessing = 0;
		}};
/* End PBXSourcesBuildPhase section */

/* Begin PBXTargetDependency section */
		{ids["target_dependency"]} /* PBXTargetDependency */ = {{
			isa = PBXTargetDependency;
			target = {ids["app_target"]} /* {APP_TARGET} */;
			targetProxy = {ids["container_proxy"]} /* PBXContainerItemProxy */;
		}};
/* End PBXTargetDependency section */

/* Begin XCBuildConfiguration section */
		{ids["project_debug"]} /* Debug */ = {{
			isa = XCBuildConfiguration;
			buildSettings = {{
				ALWAYS_SEARCH_USER_PATHS = NO;
				CLANG_ENABLE_MODULES = YES;
				CLANG_ENABLE_OBJC_ARC = YES;
				COPY_PHASE_STRIP = NO;
				DEBUG_INFORMATION_FORMAT = dwarf;
				ENABLE_STRICT_OBJC_MSGSEND = YES;
				ENABLE_TESTABILITY = YES;
				GCC_C_LANGUAGE_STANDARD = gnu11;
				GCC_DYNAMIC_NO_PIC = NO;
				GCC_NO_COMMON_BLOCKS = YES;
				GCC_OPTIMIZATION_LEVEL = 0;
				GCC_PREPROCESSOR_DEFINITIONS = (
					"DEBUG=1",
					"$(inherited)",
				);
				IPHONEOS_DEPLOYMENT_TARGET = {DEPLOYMENT_TARGET};
				MTL_ENABLE_DEBUG_INFO = INCLUDE_SOURCE;
				ONLY_ACTIVE_ARCH = YES;
				SDKROOT = iphoneos;
				SWIFT_ACTIVE_COMPILATION_CONDITIONS = DEBUG;
				SWIFT_OPTIMIZATION_LEVEL = "-Onone";
			}};
			name = Debug;
		}};
		{ids["project_release"]} /* Release */ = {{
			isa = XCBuildConfiguration;
			buildSettings = {{
				ALWAYS_SEARCH_USER_PATHS = NO;
				CLANG_ENABLE_MODULES = YES;
				CLANG_ENABLE_OBJC_ARC = YES;
				COPY_PHASE_STRIP = NO;
				DEBUG_INFORMATION_FORMAT = "dwarf-with-dsym";
				ENABLE_NS_ASSERTIONS = NO;
				ENABLE_STRICT_OBJC_MSGSEND = YES;
				GCC_C_LANGUAGE_STANDARD = gnu11;
				GCC_NO_COMMON_BLOCKS = YES;
				IPHONEOS_DEPLOYMENT_TARGET = {DEPLOYMENT_TARGET};
				MTL_ENABLE_DEBUG_INFO = NO;
				SDKROOT = iphoneos;
				SWIFT_COMPILATION_MODE = wholemodule;
				VALIDATE_PRODUCT = YES;
			}};
			name = Release;
		}};
		{ids["app_debug"]} /* Debug */ = {{
			isa = XCBuildConfiguration;
			buildSettings = {{
				CODE_SIGNING_ALLOWED = NO;
				CODE_SIGNING_REQUIRED = NO;
				CODE_SIGN_IDENTITY = "";
				CURRENT_PROJECT_VERSION = 1;
				ENABLE_PREVIEWS = NO;
				GENERATE_INFOPLIST_FILE = YES;
				INFOPLIST_KEY_UIApplicationSceneManifest_Generation = YES;
				INFOPLIST_KEY_UILaunchScreen_Generation = YES;
				INFOPLIST_KEY_UISupportedInterfaceOrientations = "UIInterfaceOrientationPortrait";
				LD_RUNPATH_SEARCH_PATHS = (
					"$(inherited)",
					"@executable_path/Frameworks",
				);
				MARKETING_VERSION = 0.1.0;
				PRODUCT_BUNDLE_IDENTIFIER = {BUNDLE_ID};
				PRODUCT_NAME = "$(TARGET_NAME)";
				SWIFT_EMIT_LOC_STRINGS = YES;
				SWIFT_VERSION = {SWIFT_VERSION};
				TARGETED_DEVICE_FAMILY = "1,2";
			}};
			name = Debug;
		}};
		{ids["app_release"]} /* Release */ = {{
			isa = XCBuildConfiguration;
			buildSettings = {{
				CODE_SIGNING_ALLOWED = NO;
				CODE_SIGNING_REQUIRED = NO;
				CODE_SIGN_IDENTITY = "";
				CURRENT_PROJECT_VERSION = 1;
				ENABLE_PREVIEWS = NO;
				GENERATE_INFOPLIST_FILE = YES;
				INFOPLIST_KEY_UIApplicationSceneManifest_Generation = YES;
				INFOPLIST_KEY_UILaunchScreen_Generation = YES;
				INFOPLIST_KEY_UISupportedInterfaceOrientations = "UIInterfaceOrientationPortrait";
				LD_RUNPATH_SEARCH_PATHS = (
					"$(inherited)",
					"@executable_path/Frameworks",
				);
				MARKETING_VERSION = 0.1.0;
				PRODUCT_BUNDLE_IDENTIFIER = {BUNDLE_ID};
				PRODUCT_NAME = "$(TARGET_NAME)";
				SWIFT_EMIT_LOC_STRINGS = YES;
				SWIFT_VERSION = {SWIFT_VERSION};
				TARGETED_DEVICE_FAMILY = "1,2";
			}};
			name = Release;
		}};
		{ids["test_debug"]} /* Debug */ = {{
			isa = XCBuildConfiguration;
			buildSettings = {{
				BUNDLE_LOADER = "$(TEST_HOST)";
				CODE_SIGNING_ALLOWED = NO;
				CODE_SIGNING_REQUIRED = NO;
				CODE_SIGN_IDENTITY = "";
				CURRENT_PROJECT_VERSION = 1;
				GENERATE_INFOPLIST_FILE = YES;
				MARKETING_VERSION = 0.1.0;
				PRODUCT_BUNDLE_IDENTIFIER = {BUNDLE_ID}.tests;
				PRODUCT_NAME = "$(TARGET_NAME)";
				SWIFT_VERSION = {SWIFT_VERSION};
				TARGETED_DEVICE_FAMILY = "1,2";
				TEST_HOST = "$(BUILT_PRODUCTS_DIR)/{APP_TARGET}.app/{APP_TARGET}";
			}};
			name = Debug;
		}};
		{ids["test_release"]} /* Release */ = {{
			isa = XCBuildConfiguration;
			buildSettings = {{
				BUNDLE_LOADER = "$(TEST_HOST)";
				CODE_SIGNING_ALLOWED = NO;
				CODE_SIGNING_REQUIRED = NO;
				CODE_SIGN_IDENTITY = "";
				CURRENT_PROJECT_VERSION = 1;
				GENERATE_INFOPLIST_FILE = YES;
				MARKETING_VERSION = 0.1.0;
				PRODUCT_BUNDLE_IDENTIFIER = {BUNDLE_ID}.tests;
				PRODUCT_NAME = "$(TARGET_NAME)";
				SWIFT_VERSION = {SWIFT_VERSION};
				TARGETED_DEVICE_FAMILY = "1,2";
				TEST_HOST = "$(BUILT_PRODUCTS_DIR)/{APP_TARGET}.app/{APP_TARGET}";
			}};
			name = Release;
		}};
/* End XCBuildConfiguration section */

/* Begin XCConfigurationList section */
		{ids["project_configs"]} /* Build configuration list for PBXProject "Bookkeeper" */ = {{
			isa = XCConfigurationList;
			buildConfigurations = (
				{ids["project_debug"]} /* Debug */,
				{ids["project_release"]} /* Release */,
			);
			defaultConfigurationIsVisible = 0;
			defaultConfigurationName = Release;
		}};
		{ids["app_configs"]} /* Build configuration list for PBXNativeTarget "{APP_TARGET}" */ = {{
			isa = XCConfigurationList;
			buildConfigurations = (
				{ids["app_debug"]} /* Debug */,
				{ids["app_release"]} /* Release */,
			);
			defaultConfigurationIsVisible = 0;
			defaultConfigurationName = Release;
		}};
		{ids["test_configs"]} /* Build configuration list for PBXNativeTarget "{TEST_TARGET}" */ = {{
			isa = XCConfigurationList;
			buildConfigurations = (
				{ids["test_debug"]} /* Debug */,
				{ids["test_release"]} /* Release */,
			);
			defaultConfigurationIsVisible = 0;
			defaultConfigurationName = Release;
		}};
/* End XCConfigurationList section */

/* Begin XCLocalSwiftPackageReference section */
		{ids["local_package"]} /* XCLocalSwiftPackageReference "{PACKAGE_RELATIVE_PATH}" */ = {{
			isa = XCLocalSwiftPackageReference;
			relativePath = {PACKAGE_RELATIVE_PATH};
		}};
/* End XCLocalSwiftPackageReference section */

/* Begin XCSwiftPackageProductDependency section */
		{ids["package_product"]} /* {PACKAGE_PRODUCT} */ = {{
			isa = XCSwiftPackageProductDependency;
			productName = {PACKAGE_PRODUCT};
		}};
/* End XCSwiftPackageProductDependency section */
	}};
	rootObject = {ids["project"]} /* Project object */;
}}
"""

    scheme = f"""<?xml version="1.0" encoding="UTF-8"?>
<Scheme LastUpgradeVersion = "1500" version = "1.7">
   <BuildAction parallelizeBuildables = "YES" buildImplicitDependencies = "YES">
      <BuildActionEntries>
         <BuildActionEntry buildForTesting = "YES" buildForRunning = "YES" buildForProfiling = "YES" buildForArchiving = "YES" buildForAnalyzing = "YES">
            <BuildableReference
               BuildableIdentifier = "primary"
               BlueprintIdentifier = "{ids["app_target"]}"
               BuildableName = "{APP_TARGET}.app"
               BlueprintName = "{APP_TARGET}"
               ReferencedContainer = "container:{APP_TARGET}.xcodeproj">
            </BuildableReference>
         </BuildActionEntry>
         <BuildActionEntry buildForTesting = "YES" buildForRunning = "NO" buildForProfiling = "NO" buildForArchiving = "NO" buildForAnalyzing = "YES">
            <BuildableReference
               BuildableIdentifier = "primary"
               BlueprintIdentifier = "{ids["test_target"]}"
               BuildableName = "{TEST_TARGET}.xctest"
               BlueprintName = "{TEST_TARGET}"
               ReferencedContainer = "container:{APP_TARGET}.xcodeproj">
            </BuildableReference>
         </BuildActionEntry>
      </BuildActionEntries>
   </BuildAction>
   <TestAction buildConfiguration = "Debug" selectedDebuggerIdentifier = "Xcode.DebuggerFoundation.Debugger.LLDB" selectedLauncherIdentifier = "Xcode.DebuggerFoundation.Launcher.LLDB" shouldUseLaunchSchemeArgsEnv = "YES">
      <Testables>
         <TestableReference skipped = "NO">
            <BuildableReference
               BuildableIdentifier = "primary"
               BlueprintIdentifier = "{ids["test_target"]}"
               BuildableName = "{TEST_TARGET}.xctest"
               BlueprintName = "{TEST_TARGET}"
               ReferencedContainer = "container:{APP_TARGET}.xcodeproj">
            </BuildableReference>
         </TestableReference>
      </Testables>
   </TestAction>
   <LaunchAction buildConfiguration = "Debug" selectedDebuggerIdentifier = "Xcode.DebuggerFoundation.Debugger.LLDB" selectedLauncherIdentifier = "Xcode.DebuggerFoundation.Launcher.LLDB" launchStyle = "0" useCustomWorkingDirectory = "NO" ignoresPersistentStateOnLaunch = "NO" debugDocumentVersioning = "YES" debugServiceExtension = "internal" allowLocationSimulation = "YES">
      <BuildableProductRunnable runnableDebuggingMode = "0">
         <BuildableReference
            BuildableIdentifier = "primary"
            BlueprintIdentifier = "{ids["app_target"]}"
            BuildableName = "{APP_TARGET}.app"
            BlueprintName = "{APP_TARGET}"
            ReferencedContainer = "container:{APP_TARGET}.xcodeproj">
         </BuildableReference>
      </BuildableProductRunnable>
   </LaunchAction>
   <ProfileAction buildConfiguration = "Release" shouldUseLaunchSchemeArgsEnv = "YES" savedToolIdentifier = "" useCustomWorkingDirectory = "NO" debugDocumentVersioning = "YES">
      <BuildableProductRunnable runnableDebuggingMode = "0">
         <BuildableReference
            BuildableIdentifier = "primary"
            BlueprintIdentifier = "{ids["app_target"]}"
            BuildableName = "{APP_TARGET}.app"
            BlueprintName = "{APP_TARGET}"
            ReferencedContainer = "container:{APP_TARGET}.xcodeproj">
         </BuildableReference>
      </BuildableProductRunnable>
   </ProfileAction>
   <AnalyzeAction buildConfiguration = "Debug">
   </AnalyzeAction>
   <ArchiveAction buildConfiguration = "Release" revealArchiveInOrganizer = "YES">
   </ArchiveAction>
</Scheme>
"""
    return pbxproj, scheme


def main() -> None:
    pbxproj, scheme = build()
    scheme_dir = PROJECT_DIR / "xcshareddata" / "xcschemes"
    scheme_dir.mkdir(parents=True, exist_ok=True)
    (PROJECT_DIR / "project.pbxproj").write_text(pbxproj, encoding="utf-8", newline="\n")
    (scheme_dir / f"{APP_TARGET}.xcscheme").write_text(scheme, encoding="utf-8", newline="\n")
    print("生成完成：")
    print(" -", (PROJECT_DIR / "project.pbxproj").relative_to(REPO))
    print(" -", (scheme_dir / f"{APP_TARGET}.xcscheme").relative_to(REPO))


if __name__ == "__main__":
    main()
