param(
    [string] $AppImage = (Join-Path $PSScriptRoot '../../Release/Windows'),
    [string] $Output = (Join-Path $PSScriptRoot '../../Release/InkRelay.exe')
)

$ErrorActionPreference = 'Stop'
$AppImage = (Resolve-Path -LiteralPath $AppImage).Path
$Output = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Output)
$launcher = Join-Path $AppImage 'InkRelay.exe'
foreach ($required in @('InkRelay.exe', 'app/InkRelay.jar', 'runtime/bin/server/jvm.dll', 'LICENSE')) {
    if (!(Test-Path -LiteralPath (Join-Path $AppImage $required) -PathType Leaf)) {
        throw "The Windows app image is missing $required"
    }
}

$framework = Join-Path $env:WINDIR 'Microsoft.NET/Framework64/v4.0.30319'
$compiler = Join-Path $framework 'csc.exe'
$archive = [IO.Path]::ChangeExtension($Output, '.payload.zip')
$iconPath = [IO.Path]::ChangeExtension($Output, '.build.ico')
if ((Test-Path -LiteralPath $archive) -or (Test-Path -LiteralPath $iconPath)) {
    throw 'A build file already exists beside the requested output.'
}

Add-Type -AssemblyName System.IO.Compression.FileSystem, System.Drawing
try {
    [IO.Compression.ZipFile]::CreateFromDirectory($AppImage, $archive)
    $icon = [Drawing.Icon]::ExtractAssociatedIcon($launcher)
    try {
        $destination = [IO.File]::Open($iconPath, [IO.FileMode]::CreateNew)
        try { $icon.Save($destination) } finally { $destination.Dispose() }
    } finally { $icon.Dispose() }

    $compilerArguments = @(
        '/nologo', '/target:winexe', '/platform:x64', '/optimize+',
        "/out:$Output", "/win32icon:$iconPath", "/resource:$archive,InkRelay.zip",
        '/reference:System.Windows.Forms.dll',
        '/reference:System.IO.Compression.dll',
        '/reference:System.IO.Compression.FileSystem.dll',
        (Join-Path $PSScriptRoot 'PortableLauncher.cs')
    )
    & $compiler @compilerArguments
    if ($LASTEXITCODE) { throw "C# compilation failed with exit code $LASTEXITCODE" }
} finally {
    foreach ($file in @($archive, $iconPath)) {
        if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file }
    }
}
