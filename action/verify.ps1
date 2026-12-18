$ErrorActionPreference='Stop'
Push-Location $PSScriptRoot
try {
    $out=Join-Path ([IO.Path]::GetTempPath()) ("action-check-"+[guid]::NewGuid())
    $cache=Join-Path ([IO.Path]::GetTempPath()) 'ontology-action-jars'
    New-Item -ItemType Directory -Force -Path $out,$cache | Out-Null
    $deps=@(
        'org.springframework:spring-context:6.2.14'
        'org.springframework:spring-beans:6.2.14'
        'org.springframework:spring-core:6.2.14'
        'org.springframework:spring-jcl:6.2.14'
        'org.springframework:spring-expression:6.2.14'
        'org.springframework:spring-aop:6.2.14'
        'org.springframework:spring-tx:6.2.14'
        'org.springframework:spring-orm:6.2.14'
        'org.springframework:spring-jdbc:6.2.14'
        'org.springframework.security:spring-security-crypto:6.5.6'
        'org.springframework.data:spring-data-commons:3.5.6'
        'org.springframework.data:spring-data-jpa:3.5.6'
        'org.projectlombok:lombok:1.18.30'
        'jakarta.annotation:jakarta.annotation-api:3.0.0'
        'jakarta.validation:jakarta.validation-api:3.1.1'
        'jakarta.persistence:jakarta.persistence-api:3.1.0'
        'org.slf4j:slf4j-api:2.0.17'
        'org.slf4j:slf4j-simple:2.0.17'
        'com.fasterxml.jackson.core:jackson-core:2.20.1'
        'com.fasterxml.jackson.core:jackson-databind:2.20.1'
        'com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.20.1'
        'com.fasterxml.jackson.dataformat:jackson-dataformat-yaml:2.20.1'
        'org.yaml:snakeyaml:2.5'
        'io.jsonwebtoken:jjwt-api:0.12.6'
        'io.jsonwebtoken:jjwt-impl:0.12.6'
        'io.jsonwebtoken:jjwt-jackson:0.12.6'
        'com.networknt:json-schema-validator:1.5.6'
        'com.ethlo.time:itu:1.10.3'
        'org.graalvm.polyglot:polyglot:24.1.2'
        'org.graalvm.sdk:collections:24.1.2'
        'org.graalvm.sdk:nativeimage:24.1.2'
        'org.graalvm.sdk:word:24.1.2'
        'com.fasterxml.jackson.core:jackson-annotations:2.20'
    )
    $jars=foreach ($dep in $deps) {
        $group,$artifact,$version=$dep.Split(':')
        $file="$artifact-$version.jar"
        $path=$group.Replace('.','/')+"/$artifact/$version/$file"
        $jar="$HOME/.m2/repository/$path"
        if (!(Test-Path $jar)) {
            $jar="$cache/$file"
            if (!(Test-Path $jar)) {
                curl.exe -fsSL --retry 3 --retry-all-errors "https://repo.maven.apache.org/maven2/$path" -o "$out/$file"
                if ($LASTEXITCODE) { throw "Dependency unavailable $dep" }
                Move-Item -LiteralPath "$out/$file" -Destination $jar
            }
        }
        $jar
    }
    $cp=$jars -join ';'
    $src=Get-ChildItem src/main/java -Recurse -Filter *.java
    # These declarations only stand in for unavailable platform types during compilation.
    Set-Content "$out/HttpContext.java" -Encoding Ascii -Value @'
package com.huawei.bsp.roa.common;
public interface HttpContext {
    void setResponseStatus(int status);
    Request getHttpServletRequest();
    interface Request { String getHeader(String name); String getRemoteAddr();  java.io.InputStream getInputStream() throws java.io.IOException; }
}
'@
    Set-Content "$out/ServiceException.java" -Encoding Ascii -Value 'package com.huawei.bsp.remoteservice.exception; public class ServiceException extends Exception {}'
    foreach ($file in $src | Where-Object Name -Like '*DelegateImpl.java') {
        $name=$file.BaseName -replace 'Impl$',''
        $source=Get-Content $file.FullName -Raw -Encoding UTF8
        $methods=[regex]::Matches($source,'public\s+String\s+\w+\s*\([^)]*\)\s*throws\s+ServiceException')
        if (!$methods.Count) { throw "No delegate methods in $name" }
        $decl=$methods | ForEach-Object { $_.Value + ';' }
        Set-Content "$out/$name.java" -Encoding Ascii -Value @"
package com.huawei.cloudsop.dteontoactionservice.delegate;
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
