param(
	[Parameter(ValueFromRemainingArguments = $true)]
	[string[]] $GradleArgs
)

$ErrorActionPreference = "Stop"

if (-not $GradleArgs -or $GradleArgs.Count -eq 0)
{
	$GradleArgs = @("run")
}

if (-not $env:JAVA_HOME -and -not (Get-Command java -ErrorAction SilentlyContinue))
{
	throw "Java was not found. Set JAVA_HOME or add Java to PATH."
}

& "$PSScriptRoot\gradlew.bat" @GradleArgs
exit $LASTEXITCODE
