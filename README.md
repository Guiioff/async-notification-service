# Async Notification Service

![Java](https://badgen.net/badge/Java/21/orange)
![Spring Boot](https://badgen.net/badge/Spring%20Boot/4/green)
![RabbitMQ](https://badgen.net/badge/RabbitMQ/AMQP/orange)
![PostgreSQL](https://badgen.net/badge/PostgreSQL/17/blue)
![Docker](https://badgen.net/badge/Docker/Compose/cyan)
![JUnit 5](https://badgen.net/badge/JUnit/5/green)
[![Mockito](https://badgen.net/badge/Mockito/5/78C257)](https://site.mockito.org/)

Serviço backend em **Java 21 + Spring Boot** para processamento assíncrono de notificações utilizando **RabbitMQ** e **PostgreSQL**.

A API desacopla a recepção da solicitação do envio efetivo da notificação, delegando o processamento para <u>workers independentes</u> com:
- **ACK manual**
- **Retry com Exponential Backoff + Jitter**
- **Dead Letter Queue (DLQ)**
- **Padrão Transactional Outbox**
- **Idempotência (API com `Idempotency-Key` + Consumer atômico)**
- **Escalabilidade horizontal**

---

## Visão Geral & Arquitetura

### Ordem Temporal (End-to-End Flow)

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API
    participant DB as PostgreSQL
    participant Relay as Outbox Relay
    participant RMQ as RabbitMQ
    participant Worker

    Client->>API: POST /v1/api/notifications (Idempotency-Key)
    API->>DB: Save notification (PENDING) + outbox_event (same tx)
    API-->>Client: 202 Accepted

    Relay->>DB: Poll PENDING events (SKIP LOCKED)
    Relay->>RMQ: Publish notification event
    Relay->>DB: Mark outbox_event as SENT

    RMQ->>Worker: Deliver message
    Worker->>DB: Claim PROCESSING (idempotent)
    Worker->>Worker: Send email

    alt Success
        Worker->>DB: Update (COMPLETED)
        Worker->>RMQ: ACK
    else Retryable failure
        Worker->>DB: Update (RETRYING)
        Worker->>RMQ: Schedule retry + ACK
    else Max retries exceeded
        Worker->>DB: Update (FAILED)
        Worker->>RMQ: NACK (send to DLQ)
    end

    Client->>API: GET /v1/api/notifications/{id}
    API->>DB: Find by id
    API-->>Client: 200 OK (current status)
```

### Ciclo de Vida da Mensagem (RabbitMQ)

```mermaid
flowchart TD
    Start(["OutboxRelay publishes message\nrouting key: notification_send"])

    Exchange{"notification_exchange\n(DirectExchange)"}
    Queue[("notification_queue")]
    Consumer["NotificationConsumer\n(ACK manual | prefetch=1)"]
    Handler["EmailNotificationHandler"]

    Decision{"Processing\nsuccessful?"}

    Ack["basicAck"]
    EndSuccess(["Message processed\n(COMPLETED)"])

    RetryCheck{"retryCount < maxRetries?"}

    PublishRetry["Publish retry + basicAck\nheader: x-retry-count + 1\nTTL: exponential backoff + jitter"]
    RetryQueue[("notification_retry_queue\n(waits for TTL)")]

    Nack["basicNack\n(requeue = false)"]
    DLExchange{"notification_dl_exchange\n(DirectExchange)"}
    DLQueue[("notification_dl_queue\n(DLQ)")]
    EndDLQ(["Message parked in DLQ\n(FAILED)"])

    Start --> Exchange
    Exchange -->|"binding: notification_send"| Queue
    Queue -->|"consume"| Consumer
    Consumer --> Handler
    Handler --> Decision

    Decision -->|"Yes"| Ack
    Ack --> EndSuccess

    Decision -->|"No"| RetryCheck

    RetryCheck -->|"Yes"| PublishRetry
    PublishRetry -->|"routing key: notification_retry"| Exchange
    Exchange -->|"binding: notification_retry"| RetryQueue
    RetryQueue -->|"TTL expired (DLX)\nrouting key: notification_send"| Exchange

    RetryCheck -->|"No"| Nack
    Nack -->|"DLX (routing key: notification_dl)"| DLExchange
    DLExchange -->|"binding: notification_dl"| DLQueue
    DLQueue --> EndDLQ

    classDef exchange fill:#fef3c7,stroke:#d97706,color:#78350f
    classDef queue fill:#dbeafe,stroke:#2563eb,color:#1e3a8a
    classDef success fill:#dcfce7,stroke:#16a34a,color:#14532d
    classDef dlq fill:#fee2e2,stroke:#dc2626,color:#7f1d1d
    classDef retry fill:#ffedd5,stroke:#ea580c,color:#7c2d12

    class Exchange,DLExchange exchange
    class Queue queue
    class RetryQueue retry
    class EndSuccess,Ack success
    class DLQueue,EndDLQ,Nack dlq
```

---

## Conceitos Explorados

- **HTTP `202 Accepted`:** sinaliza ao cliente que a solicitação foi validada, persistida e enfileirada, e não que o e-mail já foi enviado.
- **Thin Message (`NotificationMessage`):** a fila transporta apenas o `notificationId` encapsulado em um contrato dedicado (separado dos DTOs HTTP), mantendo mensagens leves, evitando dados sensíveis retidos no broker/DLQ e preservando compatibilidade para evoluções futuras do contrato.
- **ACK Manual + `basicNack(requeue = false)`:** a mensagem só é confirmada após o processamento concluir. Quando o limite de tentativas é atingido, `requeue = false` impede loops infinitos e aciona a Dead Letter Exchange para colocar a mensagem na DLQ.
- **Retry com Exponential Backoff + Jitter via TTL e DLX:** falhas recuperáveis são publicadas na `notification_retry_queue` (sem consumer) com header `x-retry-count` incrementado e `expiration` definida pelo algoritmo de exponential backoff + jitter (`baseDelay * 2^retryCount + jitter`). Ao expirar o TTL, o próprio RabbitMQ devolve a mensagem à `notification_queue` sem bloquear threads do worker.
- **Separação de processos (`api`, `relay` e `worker`) e `prefetch = 1`:** API, Outbox Relay e Workers rodam em processos independentes a partir da mesma codebase via Spring Profiles (`web-application-type: none` no `relay` e no `worker`). Com `prefetch = 1`, múltiplas instâncias de workers distribuem a carga de forma justa, e a queda de um worker durante o processamento faz o RabbitMQ reentregar automaticamente a mensagem *Unacked* para outro worker ativo.
- **Padrão Transactional Outbox:** a API persiste a `Notification` e o `OutboxEvent` na mesma transação local do PostgreSQL, eliminando o problema de *dual write*. O `OutboxRelay` consulta eventos `PENDING` em lotes usando `FOR UPDATE SKIP LOCKED` (permitindo múltiplas instâncias sem duplicar leitura), publica no RabbitMQ e marca como `SENT`, garantindo resiliência mesmo quando o broker está temporariamente indisponível.
- **Idempotência em duas camadas (API + Consumer):**
  - **API:** exige o header `Idempotency-Key` persistido com constraint `UNIQUE` na tabela `notifications` dentro da mesma transação ACID do Outbox (evitando duplicações em retries HTTP). Requisições repetidas retornam a notificação original sem gerar novo evento.
  - **Consumer:** executa um `UPDATE` atômico no PostgreSQL (`status` só muda para `PROCESSING` se estiver em `PENDING` ou `RETRYING`).

---

## Endpoints & Estados

### `POST /v1/api/notifications`
Aceita uma nova solicitação de notificação e retorna `202 Accepted`. Exige o header **`Idempotency-Key`** (não vazio) para garantir idempotência em retries HTTP.

**Headers:**
```http
Idempotency-Key: 550e8400-e29b-41d4-a716-446655440000
Content-Type: application/json
```

**Request:**
```json
{
  "recipient": "user@email.com",
  "subject": "Bem-vindo!",
  "message": "Sua conta foi criada."
}
```

**Response (`202 Accepted`):**
```json
{
  "id": "d0f52995-1ccd-46bd-baad-fd383768a2c8",
  "recipient": "user@email.com",
  "subject": "Bem-vindo!",
  "status": "PENDING",
  "createdAt": "2026-12-02T14:30:00Z",
  "updatedAt": "2026-12-02T14:30:00Z"
}
```

> **Simulando falhas (Retries → DLQ):** inclua a palavra `"falhar"` no campo `message` para disparar falhas controladas no `EmailNotificationHandler` e observar o ciclo de retries com backoff exponencial até a `notification_dl_queue`.

### `GET /v1/api/notifications/{id}`
Consulta os dados e o status atual da notificação.

| Status | Significado |
| --- | --- |
| `PENDING` | Salva no banco e enfileirada aguardando a 1ª tentativa |
| `PROCESSING` | Em processamento por um worker |
| `RETRYING` | Falhou temporariamente e aguarda o TTL de backoff na fila de retry |
| `COMPLETED` | Enviada com sucesso e confirmada via `basicAck` |
| `FAILED` | Esgotou o limite de tentativas e foi roteada para a DLQ via `basicNack` |

---

## Como Executar Localmente

### 1. Subir a infraestrutura (PostgreSQL + RabbitMQ)
```bash
docker compose up -d
```
- RabbitMQ Management UI: `http://localhost:15672`

### 2. Configurar variáveis de ambiente
Copie o arquivo `.env.example`:

```bash
cp .env.example .env
```
e defina os valores para as variáveis de ambiente:
```env
SERVER_PORT=8080

DB_HOST=localhost
DB_PORT=5432
DB_NAME=notifications
DB_USERNAME=postgres
DB_PASSWORD=postgres

RABBITMQ_HOST=localhost
RABBITMQ_AMQP_PORT=5672
RABBITMQ_USER=guest
RABBITMQ_PASSWORD=guest

MAX_RETRIES=3
BASE_DELAY_SECONDS=5

SEARCH_LIMIT=10
FIX_DELAY_RELAY_MS=5000
```

### 3. Executar API, Outbox Relay e Workers em processos separados

**Terminal 1 — API (`profile: api`):**
```bash
SPRING_PROFILES_ACTIVE=api ./mvnw spring-boot:run
```

**Terminal 2 — Outbox Relay (`profile: relay`):**
```bash
SPRING_PROFILES_ACTIVE=relay ./mvnw spring-boot:run
```

**Terminal 3 (e 4, 5...) — Workers (`profile: worker`):**
```bash
SPRING_PROFILES_ACTIVE=worker ./mvnw spring-boot:run
```
> Como os perfis `relay` e `worker` rodam com `web-application-type: none`, é possível subir várias instâncias simultâneas sem conflito de porta e acompanhar o balanceamento (`prefetch = 1`) na UI do RabbitMQ ou nos logs dos processos.

### 4. Executar os testes unitários
```bash
./mvnw test -Dtest=NotificationServiceTest,EmailNotificationHandlerTest,NotificationConsumerTest,OutboxRelayTest
```

## Próximos Passos
- [x] Implementar **Transactional Outbox** para resolver o *dual write* entre PostgreSQL e RabbitMQ
- [x] Implementar **Idempotência** na API (`Idempotency-Key`) e no Consumer (proteção contra entregas duplicadas)

