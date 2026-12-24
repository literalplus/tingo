{
  description = "Tingo development environment";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs = { nixpkgs, ... }:
    let
      systems = [
        "x86_64-linux"
        "aarch64-linux"
        "aarch64-darwin"
      ];
      forAllSystems = f: builtins.listToAttrs (map
        (system: {
          name = system;
          value = f system;
        })
        systems);
    in
    {
      devShells = forAllSystems (system:
        let
          pkgs = import nixpkgs { inherit system; };
        in
        {
          default = pkgs.mkShell {
            packages = with pkgs; [
              jdk17
              gradle
              nodejs_22
            ];

            shellHook = ''
              echo "Tingo toolchain ready (Java 17, Gradle, Node.js)."
              echo "Use: ./gradlew build"
            '';
          };
        });
    };
}
