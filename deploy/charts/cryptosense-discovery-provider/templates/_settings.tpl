{{/*
What is fixed for this connector and not a choice of the user. The README of chart-lib describes the settings:
https://github.com/OmniTrustILM/helm-common#settings
*/}}
{{- define "cryptosense-discovery-provider.settings" -}}
{{- /* the default is the chart name, which is an alias with capital letters in the platform chart */}}
containerName: cryptosense-discovery-provider
names:
  deployment: cryptosense-discovery-provider-deployment
  service: cryptosense-discovery-provider-service
  secret: cryptosense-discovery-provider-secret
probePaths:
  liveness: /health/liveness
  readiness: /health/readiness
  startup: /health/liveness
testPath: /health/readiness
env:
  - name: PORT
    value: {{ .Values.service.port | quote }}
  - name: LOGGING_LEVEL_COM_OTILM
    value: {{ .Values.logging.level | quote }}
  {{- with .Values.analyzer.allowedUrls }}
  - name: ANALYZER_ALLOWED_URLS
    value: {{ . | quote }}
  {{- end }}
{{- /* values.yaml has the keys of the older charts, so a key that is missing was set to null by the user */}}
legacyValues: true
proxy: true
database:
  env: jdbc
{{- end -}}
