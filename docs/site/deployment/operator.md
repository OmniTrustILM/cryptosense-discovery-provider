---
sidebar_position: 2
sidebar_label: Kubernetes Operator
---

# Deploy with the Kubernetes Operator

First [prepare the database and the access to the image](index.md).

## 1. Create the Secret

The Secret holds the credentials of the database user:

```bash
kubectl -n ilm create secret generic cryptosense-discovery-provider-secret \
  --from-literal=username=cryptosense \
  --from-literal=password='<DB_PASSWORD>'
```

## 2. Create the `Connector` resource

Save this as `cryptosense-discovery-provider.yaml`:

```yaml
apiVersion: otilm.com/v1alpha1
kind: Connector
metadata:
  name: cryptosense-discovery-provider
  namespace: ilm
spec:
  replicas: 1
  image:
    repository: hub.omnitrustregistry.com/ilm-private/cryptosense-discovery-provider
    tag: "<VERSION>"
    pullSecrets:
      - ilm-registry
  service:
    port: 8080
  securityContext:
    runAsNonRoot: true
    readOnlyRootFilesystem: true
  volumes:
    - name: tmp
      mountPath: /tmp
      emptyDir:
        medium: Memory
        sizeLimit: 1Mi
  env:
    - name: JDBC_URL
      value: "jdbc:postgresql://postgres.example.com:5432/cryptosense?characterEncoding=UTF-8"
  secretRefs:
    - name: cryptosense-discovery-provider-secret
      type: env
      keys:
        - secretKey: username
          envVar: JDBC_USERNAME
        - secretKey: password
          envVar: JDBC_PASSWORD
  probes:
    liveness:
      path: /health/liveness
    readiness:
      path: /health/readiness
    startup:
      path: /health/liveness
      failureThreshold: 45
  healthCheck:
    path: /v1/health
```

Adjust these values:

| Value | What to set |
|---|---|
| `namespace` | The namespace of the platform. See [Network access](#network-access) for another one |
| `<VERSION>` | A [released version](https://github.com/OmniTrustILM/cryptosense-discovery-provider/releases) of the connector |
| `JDBC_URL` | The address and the name of your database |

For a self-hosted Analyzer, also set [`ANALYZER_ALLOWED_URLS`](configuration.md#use-a-self-hosted-analyzer).

If other workloads share the namespace, or if the platform runs in another one, set up the [network access](#network-access) first. Then apply the resource:

```bash
kubectl apply -f cryptosense-discovery-provider.yaml
```

## 3. Check the deployment

```bash
kubectl -n ilm get connector cryptosense-discovery-provider
```

Wait until `PHASE` is `Running` and `HEALTHY` is `True`. If the pod does not start, see [Troubleshooting](../troubleshooting.md).

## 4. Register the connector

The operator registers only connectors with a v2 interface. Do not add `registration` to the resource. In the platform, add the connector by hand:

1. Enter the URL `http://cryptosense-discovery-provider.ilm.svc.cluster.local:8080`, keep the authentication type `None`, and select **Connect**.
2. Open the tab **v1**. The form opens **v2** first, which this connector does not have.
3. Enter a name, for example `Cryptosense-Discovery-Provider`, and create the connector.

Continue with the [integration guide](../integration-guide.md).

## Network access

The connector does not authenticate its callers. The operator creates a NetworkPolicy that admits all pods in the namespace of the connector, and the operator itself. If the platform runs in another namespace, also apply the [policy of the Helm guide](helm.md#2-restrict-network-access), with another `metadata.name`, because the operator uses `cryptosense-discovery-provider`, and with this `from`:

```yaml
- from:
    - namespaceSelector:
        matchLabels:
          kubernetes.io/metadata.name: <PLATFORM_NAMESPACE>
      podSelector:
        matchLabels:
          app.kubernetes.io/name: platform-core
```

The pods of ILM Core have the label `platform-core` if the platform was installed with its Helm chart, and `core` if the Kubernetes Operator runs it.

If other workloads share the namespace, set `spec.networkPolicy.enabled` to `false` and apply your own policy first. It must admit ILM Core and the operator, whose pods have the label `app.kubernetes.io/name: ilm-operator`.

## Change or remove the connector

Change the resource and apply it again. The [configuration reference](configuration.md) lists the settings, and [The Connector CR](https://docs.otilm.com/docs/certificate-key/installation-guide/deployment/deployment-operator/custom-resources/connector) describes all fields. The operator restarts the pod when the Secret changes.

When you delete the resource, the database, the Secret and the registration in the platform remain. Remove the registration in the platform by hand.
