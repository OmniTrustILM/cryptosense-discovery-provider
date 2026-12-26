---
sidebar_position: 1
sidebar_label: Helm
---

# Deploy with Helm

First [prepare the database and the access to the image](index.md).

## 1. Write the values

Save this as `values.yaml`, with the address and the credentials of your database:

```yaml
image:
  pullSecrets:
    - ilm-registry
database:
  host: postgres.example.com
  port: 5432
  name: cryptosense
  username: cryptosense
  password: "<DB_PASSWORD>"
global:
  database:
    pgBouncer:
      enabled: false    # connect to the database directly
```

By default, the chart connects through the PgBouncer of the platform, at `pg-bouncer-service:5432`. Turn it off as shown when you use your own database.

The file contains the password of the database, so protect it. The chart stores the password in the Secret `cryptosense-discovery-provider-secret`, and Helm keeps it in its release history.

For a self-hosted Analyzer, also set [`analyzer.allowedUrls`](configuration.md#use-a-self-hosted-analyzer).

## 2. Restrict network access

The connector does not authenticate its callers, and the chart creates no NetworkPolicy. Anyone who reaches the connector can read and delete its discoveries. Admit only ILM Core before you install it. The network plugin of the cluster must enforce NetworkPolicies.

This example fits a platform that its Helm chart installed in the same namespace. If the Kubernetes Operator runs the platform, replace `platform-core` with `core`:

```yaml
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: cryptosense-discovery-provider
  namespace: ilm
spec:
  podSelector:
    matchLabels:
      app.kubernetes.io/name: cryptosense-discovery-provider
  policyTypes: [Ingress]
  ingress:
    - from:
        - podSelector:
            matchLabels:
              app.kubernetes.io/name: platform-core
        - podSelector:
            matchLabels:
              app.kubernetes.io/component: test-connection
      ports:
        - port: 8080
```

The second entry admits the pod that `helm test` starts. Check the labels of your Core pods:

```bash
kubectl -n ilm get pods --show-labels
```

Then save the policy as `networkpolicy.yaml` and apply it:

```bash
kubectl apply -f networkpolicy.yaml
```

## 3. Install the chart

Replace `<VERSION>` with a [released version](https://github.com/OmniTrustILM/cryptosense-discovery-provider/releases) of the connector:

```bash
helm install cryptosense-discovery-provider \
  oci://hub.omnitrustregistry.com/ilm-helm/cryptosense-discovery-provider \
  --version <VERSION> --namespace ilm --values values.yaml --wait
```

## 4. Check the deployment

Forward the port in one terminal:

```bash
kubectl -n ilm port-forward service/cryptosense-discovery-provider-service 8080:8080
```

And read the health in another:

```bash
curl -s http://localhost:8080/v1/health
```

The `status` must be `ok`. If the pod does not start, see [Troubleshooting](../troubleshooting.md).

## 5. Register the connector

In the platform, add a connector:

1. Enter the URL `http://cryptosense-discovery-provider-service.ilm.svc.cluster.local:8080`, keep the authentication type `None`, and select **Connect**.
2. Open the tab **v1**. The form opens **v2** first, which this connector does not have.
3. Enter a name, for example `Cryptosense-Discovery-Provider`, and create the connector.

Continue with the [integration guide](../integration-guide.md).

## Change other values

The [configuration reference](configuration.md) lists the settings of the connector. All values of the chart, with their descriptions:

```bash
helm show values oci://hub.omnitrustregistry.com/ilm-helm/cryptosense-discovery-provider --version <VERSION>
```

Apply a change with `helm upgrade` and the same options as in step 3. After you change the credentials of the database, also restart the pod yourself:

```bash
kubectl -n ilm rollout restart deployment cryptosense-discovery-provider-deployment
```
