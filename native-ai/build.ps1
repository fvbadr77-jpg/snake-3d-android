param(
    [Parameter(Mandatory=$true)][string]$NdkPath,
    [Parameter(Mandatory=$true)][string]$WorkDir
)
$ErrorActionPreference = 'Stop'
$revision = '7b923e60af99239b876f33c192b736623ab573cf'
$project = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$ndk = (Resolve-Path $NdkPath).Path
$work = [System.IO.Path]::GetFullPath($WorkDir)
New-Item -ItemType Directory -Path $work -Force | Out-Null
$source = Join-Path $work 'llama.cpp'
if (-not (Test-Path (Join-Path $source '.git'))) {
    git init $source
    if ($LASTEXITCODE -ne 0) { throw 'Git init failed' }
    git -C $source remote add origin https://github.com/ggml-org/llama.cpp.git
    if ($LASTEXITCODE -ne 0) { throw 'Remote setup failed' }
    git -C $source fetch --depth 1 origin $revision
    if ($LASTEXITCODE -ne 0) { throw 'Fetch failed' }
}
git -C $source checkout --detach $revision
if ($LASTEXITCODE -ne 0) { throw 'Checkout failed' }
foreach ($abi in @('arm64-v8a', 'armeabi-v7a', 'x86_64')) {
    $build = Join-Path $work "build-$abi"
    $arguments = @('-S', (Join-Path $project 'native-ai'), '-B', $build, '-G', 'Ninja',
        "-DCMAKE_TOOLCHAIN_FILE=$ndk/build/cmake/android.toolchain.cmake",
        "-DANDROID_ABI=$abi", '-DANDROID_PLATFORM=android-24', '-DANDROID_STL=c++_static',
        '-DCMAKE_BUILD_TYPE=Release', "-DLLAMA_SOURCE_DIR=$source")
    & cmake @arguments
    if ($LASTEXITCODE -ne 0) { throw "Configure failed for $abi" }
    cmake --build $build --target snake_llm --parallel 4
    if ($LASTEXITCODE -ne 0) { throw "Build failed for $abi" }
    $destination = Join-Path $project "app/src/main/jniLibs/$abi"
    New-Item -ItemType Directory -Path $destination -Force | Out-Null
    $library = Join-Path $destination 'libsnake_llm.so'
    Copy-Item -LiteralPath (Join-Path $build 'libsnake_llm.so') -Destination $library -Force
    & (Join-Path $ndk 'toolchains/llvm/prebuilt/windows-x86_64/bin/llvm-strip.exe') --strip-unneeded $library
    if ($LASTEXITCODE -ne 0) { throw "Strip failed for $abi" }
}
