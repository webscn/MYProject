# 一键编译（可加 run 参数直接启动）
# Note: 必须在项目根目录运行 —— SoundPlayer/SaveManager 按工作目录找声音与 saves/。
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

if (Test-Path out) { Remove-Item out -Recurse -Force }
New-Item -ItemType Directory out | Out-Null

$files = (Get-ChildItem src -Recurse -Filter *.java).FullName
Write-Host "编译 $($files.Count) 个源文件 ..." -ForegroundColor Cyan
javac -encoding UTF-8 -d out $files
if ($LASTEXITCODE -ne 0) {
    Write-Host "编译失败" -ForegroundColor Red
    exit 1
}
Write-Host "编译完成 -> out\" -ForegroundColor Green

if ($args.Count -gt 0 -and $args[0] -eq "run") {
    java -cp out chess.ChessApp
}
