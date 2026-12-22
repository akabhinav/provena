{{/* The labels that every object carries. Pass (dict "root" $ "name" "studio-api"). */}}
{{- define "provena.labels" -}}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/instance: {{ .root.Release.Name }}
app.kubernetes.io/part-of: provena
app.kubernetes.io/version: {{ .root.Values.image.tag | quote }}
{{- end }}

{{/* The labels that find the pods of one service. They may never change. */}}
{{- define "provena.selector" -}}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/instance: {{ .root.Release.Name }}
{{- end }}

{{- define "provena.image" -}}
{{ required "Set image.registry" .root.Values.image.registry }}/{{ .name }}:{{ required "Set image.tag" .root.Values.image.tag }}
{{- end }}

{{/* No service runs as root, writes to its own files, or gains rights. */}}
{{- define "provena.containerSecurity" -}}
allowPrivilegeEscalation: false
readOnlyRootFilesystem: true
capabilities: { drop: [ALL] }
{{- end }}
