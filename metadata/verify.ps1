$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $out = Join-Path ([IO.Path]::GetTempPath()) ("metadata-check-" + [guid]::NewGuid())
    New-Item -ItemType Directory -Path $out | Out-Null
    java "-Dfile.encoding=UTF-8" src/test/java/ParseCheck.java
    if ($LASTEXITCODE) { throw 'Syntax check failed' }
    $base = 'src/main/java/com/dteontometadataservice/ontology'
    $repo = "$HOME/.m2/repository"
    $jars = @(
        "$repo/org/springframework/spring-*/6.2.14/*.jar"
        "$repo/tools/jackson/core/*/3.0.2/*.jar"
        "$repo/com/fasterxml/jackson/core/jackson-annotations/2.20/*.jar"
        "$repo/org/projectlombok/lombok/1.18.30/*.jar"
        "$repo/org/yaml/snakeyaml/2.5/*.jar"
    )
    $cp = (Get-ChildItem -Path $jars -File).FullName -join [IO.Path]::PathSeparator
    $src = (Get-ChildItem "$base/model","$base/service","$base/config","$base/dao/entity","$base/constants" -Filter *.java).FullName
    $src += @("$base/dao/OpenSearchUtils.java", "$base/impl/SemanticDelegateHelper.java", "$base/dao/OpenSearchConnectionInfo.java")
    javac -encoding UTF-8 -cp $cp -d $out $src src/test/java/RecoveryCheck.java
    if ($LASTEXITCODE) { throw 'Compilation failed' }
    Write-Output "Compiled source files: $($src.Count)"
    java -ea -cp "$cp$([IO.Path]::PathSeparator)$out" RecoveryCheck
    if ($LASTEXITCODE) { throw 'Recovery check failed' }
} finally {
    Pop-Location
}
