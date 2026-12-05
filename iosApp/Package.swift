// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "MSPlayerIOS",
    platforms: [
        .iOS(.v16)
    ],
    products: [
        .library(
            name: "MSPlayerIOSKit",
            targets: ["MSPlayerIOSKit"]
        )
    ],
    targets: [
        .target(
            name: "MSPlayerIOSKit",
            path: "MSPlayerIOS",
            exclude: ["Info.plist", "MSPlayerIOSApp.swift"]
        )
    ]
)
