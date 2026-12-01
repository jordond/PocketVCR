// swift-tools-version: 5.9
import PackageDescription
let package = Package(
  name: "core",
  platforms: [
    .iOS("16.0")
  ],
  products: [
    .library(
      name: "core",
      type: .none,
      targets: ["core"]
    )
  ],
  dependencies: [
    .package(
      url: "https://github.com/getsentry/sentry-cocoa.git",
      exact: "9.36.0"
    )
  ],
  targets: [
    .target(
      name: "core",
      dependencies: [
        .product(
          name: "Sentry",
          package: "sentry-cocoa"
        )
      ]
    )
  ]
)
