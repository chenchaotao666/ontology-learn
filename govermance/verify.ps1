$ErrorActionPreference='Stop'
Push-Location $PSScriptRoot
try {
    $out=Join-Path ([IO.Path]::GetTempPath()) ("governance-check-"+[guid]::NewGuid())
    New-Item -ItemType Directory -Path $out | Out-Null
    $repo="$HOME/.m2/repository"
    $cp=(Get-ChildItem "$repo/org/springframework/spring-*/6.2.14/*.jar","$repo/tools/jackson/core/*/3.0.2/*.jar","$repo/com/fasterxml/jackson/core/jackson-annotations/2.20/*.jar","$repo/org/projectlombok/lombok/1.18.30/*.jar","$repo/org/yaml/snakeyaml/2.5/*.jar","$repo/jakarta/annotation/jakarta.annotation-api/3.0.0/*.jar").FullName -join ';'
    $src=Get-ChildItem src/main/java -Recurse -Filter *.java
    # These declarations only stand in for unavailable platform types during compilation.
    Set-Content "$out/HttpContext.java" -Encoding Ascii -Value @'
package com.huawei.bsp.roa.common;
public interface HttpContext {
    void setResponseStatus(int status);
    Request getHttpServletRequest();
    interface Request { java.io.InputStream getInputStream() throws java.io.IOException; }
}
'@
    Set-Content "$out/ServiceException.java" -Encoding Ascii -Value 'package com.huawei.bsp.remoteservice.exception; public class ServiceException extends Exception {}'
    foreach ($file in $src | Where-Object Name -Like '*DelegateImpl.java') {
        $name=$file.BaseName -replace 'Impl$',''
        $methods=Get-Content $file.FullName -Encoding UTF8 | Where-Object { $_ -match 'public .* throws ServiceException' }
        $decl=$methods -replace ' \{$',';'
        Set-Content "$out/$name.java" -Encoding Ascii -Value @"
package com.huawei.cloudsop.dteontologygovernanceservice.delegate;
import com.huawei.bsp.roa.common.HttpContext;
import com.huawei.bsp.remoteservice.exception.ServiceException;
public interface $name {
$($decl -join [Environment]::NewLine)
}
"@
    }
    $files=$src.FullName + (Get-ChildItem "$out/*.java").FullName
    javac -encoding UTF-8 -cp $cp -d $out $files src/test/java/RecoveryCheck.java
    if ($LASTEXITCODE) { throw 'Compilation failed' }
    Write-Output "Compiled $($src.Count) main files with temporary platform declarations"
    java -ea -cp "$cp;$out" RecoveryCheck
    if ($LASTEXITCODE) { throw 'Tests failed' }
} finally {
    Pop-Location
}
