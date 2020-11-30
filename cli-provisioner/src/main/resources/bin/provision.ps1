if(-not $env:JAVA_HOME)
{
	if (!(Test-Path "\dependancy\jre.zip")) {
		echo "Java is not installed, Downloading now."
		iwr -outf .\dependancy\jre.zip https://github.com/AdoptOpenJDK/openjdk11-binaries/releases/download/jdk-11.0.8%2B10/OpenJDK11U-jre_x86-32_windows_hotspot_11.0.8_10.zip
		Expand-Archive -Path .\dependancy\jre.zip -DestinationPath .\dependancy
	}
	
	.\dependancy\jdk-11.0.8+10-jre\bin\java.exe -jar cli-provisioner.jar
	break
} else {
	java -jar cli-provisioner.jar
}