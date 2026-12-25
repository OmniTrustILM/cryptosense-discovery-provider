#!/bin/sh

appHome="/opt/cryptosense-discovery-provider"
source ${appHome}/static-functions

log "INFO" "Launching the Cryptosense Discovery Provider"
java $JAVA_OPTS -jar ./app.jar

#exec "$@"