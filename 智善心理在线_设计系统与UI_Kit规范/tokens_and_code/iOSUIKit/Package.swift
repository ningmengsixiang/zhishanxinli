// swift-tools-version:5.9
import PackageDescription

let package = Package(
    name: "ZhishanUIKit",
    platforms: [.iOS(.v15)],
    products: [.library(name: "ZhishanUIKit", targets: ["ZhishanUIKit"])],
    targets: [
        .target(
            name: "ZhishanUIKit",
            path: "Sources/ZhishanUIKit",
            resources: [.process("Resources")]
        )
    ]
)
