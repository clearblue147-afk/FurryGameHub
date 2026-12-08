# 还原超出 GitHub 单文件 100MB 上限的资源（EXE 兼容插件的 x86_64 rootfs）
# 用法：powershell -ExecutionPolicy Bypass -File restore-blobs.ps1
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

$target = "app/src/main/assets/rootfs-x86_64.txz"
$expect = "898d21b47528fde3d846be79f6c70c5ea072756aef00a60c04c45b90a66cedb3"

if (-not (Test-Path $target)) {
    Write-Host "正在合并分卷 -> $target"
    $parts = Get-ChildItem "blobs/rootfs-x86_64.txz.part-*" | Sort-Object Name
    $out = [System.IO.File]::Create((Join-Path (Get-Location) $target))
    foreach ($p in $parts) {
        $bytes = [System.IO.File]::ReadAllBytes($p.FullName)
        $out.Write($bytes, 0, $bytes.Length)
    }
    $out.Close()
}

$actual = (Get-FileHash $target -Algorithm SHA256).Hash.ToLower()
if ($actual -eq $expect) {
    Write-Host "校验通过：$target"
} else {
    Write-Host "校验失败：期望 $expect 实际 $actual"
    exit 1
}
