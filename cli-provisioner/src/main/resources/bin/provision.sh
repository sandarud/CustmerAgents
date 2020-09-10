#!/bin/bash
#
#  Copyright (c) 2020, Entgra (pvt) Ltd. (http://entgra.io)
#
#  All Rights Reserved.
#
#  Unauthorized copying of this file, via any medium is strictly prohibited.
#  Proprietary and confidential.
#

JRE_FILE_LINUX=https://github.com/AdoptOpenJDK/openjdk11-binaries/releases/download/jdk-11.0.8%2B10/OpenJDK11U-jre_x64_linux_hotspot_11.0.8_10.tar.gz
JRE_FILE_MAC=https://github.com/AdoptOpenJDK/openjdk11-binaries/releases/download/jdk-11.0.8%2B10/OpenJDK11U-jre_x64_mac_hotspot_11.0.8_10.tar.gz

checkJava () {
    if type -p java; then
        echo Found java executable in PATH
    elif [[ -n "$JAVA_HOME" ]] && [[ -x "$JAVA_HOME/bin/java" ]];  then
        echo found java executable in JAVA_HOME
    else
        echo "Using open JDK"
        if [ ! -f "dependancy/jre.tar.gz" ]; then
            echo "Downloading Java. This can take few minutes..."
            download $1 dependancy/jre.tar.gz
            mkdir dependancy/jre
            tar -xf dependancy/jre.tar.gz -C dependancy/jre/
            echo "Downloading Java Complete."
        fi
        return 1;
    fi
    return 0;
}

download () {
    url=$1
    filename=$2

    if [ -x "$(which wget)" ] ; then
        wget -q $url -O $filename
    elif [ -x "$(which curl)" ]; then
        curl -o $filename -sfL $url
    else
        echo "Could not find curl or wget, please install one." >&2
        exit
    fi
}

case $(uname) in
      Linux*)   echo "Detected linux"
                checkJava $JRE_FILE_LINUX
                if [ $? -eq 1 ]
                then
                    dependancy/jre/jdk-11.0.8+10-jre/bin/java -jar cli-provisioner.jar -j ./dependancy/jre/jdk-11.0.8+10-jre/
                else
                    java -jar cli-provisioner.jar
                fi;;
      Darwin*)  echo "Detected macOS"
                checkJava $JRE_FILE_MAC
                if [ $? -eq 1 ]
                then
                    dependancy/jre/jdk-11.0.8+10-jre/Contents/Home/bin/java -jar cli-provisioner.jar -j ./dependancy/jre/jdk-11.0.8+10-jre/
                else
                    java -jar cli-provisioner.jar
                fi;;
  	  *)
                echo -n "Unsupported OS"
    		    ;;

esac

