---
sidebar_position: 3
---

# Configuration reference

The connector reads its settings from environment variables when it starts. You enter the API key, the project and the report [in the platform](../integration-guide.md).

| Method | Where to set a variable |
|---|---|
| Helm | The chart value in the table |
| Kubernetes Operator | `spec.env` of the `Connector` resource, or `spec.secretRefs` for a value from the Secret |

If you deployed the connector with the platform chart, put the chart values under `cryptosenseDiscoveryProvider` in the values of the platform.

<!-- ilm:parameters -->

| Variable | Default | Helm chart value | Description |
|---|---|---|---|
| `JDBC_URL` | none, required | set from `database.*` | JDBC URL of the PostgreSQL database |
| `JDBC_USERNAME` | none, required | `existingSecret`, key `username` | User of the database |
| `JDBC_PASSWORD` | none, required | `existingSecret`, key `password` | Password of the database user |
| `ANALYZER_ALLOWED_URLS` | `https://analyzer.cryptosense.com/api/v2` | `analyzer.allowedUrls` | Analyzer API URLs that the connector may call, separated by commas. See [Use a self-hosted Analyzer](#use-a-self-hosted-analyzer) |
| `LOGGING_LEVEL_COM_OTILM` | `INFO` | `logging.level` | Level of the log lines of the connector: `TRACE`, `DEBUG`, `INFO`, `WARN` or `ERROR` |
| `DB_SCHEMA` | `cryptosense` | `additionalEnv.variables` | Schema of the connector in the database |
| `PORT` | `8080` | `service.port` | Port the connector listens on. With the Kubernetes Operator, set `spec.service.port` to the same value |
| `JAVA_OPTS` | empty | `additionalEnv.variables` | Options of the Java virtual machine, such as `-Xmx512m` |

<!-- /ilm:parameters -->

Without `existingSecret`, the chart creates the Secret `cryptosense-discovery-provider-secret` from `database.username` and `database.password`. Helm then keeps these values in its release history, so prefer your own Secret. Your Secret must have another name than this one. When you change the user name or the password in the values and upgrade, the pod restarts.

## Set a variable that has no chart value

Add it to `additionalEnv.variables`:

```yaml
additionalEnv:
  variables:
    - name: JAVA_OPTS
      value: "-Xmx512m"
```

## Use a self-hosted Analyzer

The connector sends the API key only to the URLs in `ANALYZER_ALLOWED_URLS`. By default, this is only the Analyzer at `analyzer.cryptosense.com`. For your own Analyzer, set the URL of its API. With Helm:

```yaml
analyzer:
  allowedUrls: "https://analyzer.example.com/api/v2"
```

With the Kubernetes Operator, add this entry under `spec.env`:

```yaml
- name: ANALYZER_ALLOWED_URLS
  value: "https://analyzer.example.com/api/v2"
```

- **The URL must be exactly the one that you enter in the discovery**, with the same path and without an additional `/` at the end.
- **Your value replaces the default.** To use both Analyzers, list both URLs, separated by a comma.
- **The platform accepts only some host names.** The name must be in lowercase and have at least one dot, and its last part must have two to five letters. `analyzer.example.com` and `analyzer.corp.local` work. An IP address, `analyzer` and `analyzer.corp.internal` do not.

## Trust a private certificate authority

By default, the connector trusts the public certificate authorities that Java knows. If the certificate of your Analyzer comes from a private one, give the connector a trust store.

You need the certificate of the certificate authority as `ca.crt`, and a Java installation, version 21 or later, on your computer.

1. Copy the trust store of Java, so that the public certificate authorities stay trusted, and add your own:

   ```bash
   cp "$JAVA_HOME/lib/security/cacerts" truststore.p12
   chmod u+w truststore.p12
   keytool -importcert -noprompt -alias analyzer-ca -file ca.crt \
     -keystore truststore.p12 -storepass changeit
   ```

   `changeit` is the standard password of this file. The file holds only public certificates.

2. Store it in the cluster:

   ```bash
   kubectl -n ilm create configmap analyzer-truststore --from-file=truststore.p12
   ```

3. Mount it and tell Java to use it. With Helm, add this to `values.yaml` and upgrade the release:

   ```yaml
   additionalEnv:
     variables:
       - name: JAVA_OPTS
         value: "-Djavax.net.ssl.trustStore=/etc/analyzer-truststore/truststore.p12 -Djavax.net.ssl.trustStorePassword=changeit"
   additionalVolumes:
     - name: truststore
       configMap:
         name: analyzer-truststore
   additionalVolumeMounts:
     - name: truststore
       mountPath: /etc/analyzer-truststore
       readOnly: true
   ```

   With the Kubernetes Operator, add these entries under `spec`, and apply the resource:

   ```yaml
   configMapRefs:
     - name: analyzer-truststore
       type: volume
       mountPath: /etc/analyzer-truststore
   env:
     - name: JAVA_OPTS
       value: "-Djavax.net.ssl.trustStore=/etc/analyzer-truststore/truststore.p12 -Djavax.net.ssl.trustStorePassword=changeit"
   ```

   Keep the other entries of `env`. If `JAVA_OPTS` is already there, change its value instead of adding a second entry.

If you change the trust store later with Helm, restart the pod. The operator restarts it itself.
