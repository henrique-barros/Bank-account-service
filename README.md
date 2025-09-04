# Serviço de contas 

## 1. Descrição
Serviço que lê eventos de abertura de contas em uma fila SQS
e fornece uma API para operação de transações financeiras
nessas contas.

## 2. Como rodar

### 2.1 Inicializando o projeto
``docker compose up --build``

Com isso ele já vai começar a consumir a fila do SQS
para abertura de contas

### 2.2 Visualizar os logs do account service

É particularmente útil para ver as contas que estão sendo
criadas para usar o id delas para seguir no teste
de transações
```
docker logs -f account-service
```

### 2.3 Fazendo uma request de transação
````
curl --location 'localhost:8080/transaction' \
--header 'Content-Type: application/json' \
--data '{
    "type": "DEBIT",
    "amount": 105,
    "currency": "BRL",
    "accountId": "ed9716c4-6e18-4de8-a230-b4e0c8094e7b"
}'
````

## 3. Decisões e tradeoffs

### 3.1 Banco de dados
Nesse teste foi utilizado um banco de dados in-memory
com ConcurrentHashMap, para simplicidade.

Em produção faz sentido usar um banco de dados
Postgres para transações ACID, optimistic lock e
índices.

### 3.2 Resiliência com DLQ

Criei um placeholder para simular salvar mensagens
do SQS que não puderam ser processadas em uma DLQ.

### 3.3 Uso de inteiros ao invés de float / decimal

Estou armazenando os valores monetários como inteiro
na unidade mais básica da moeda (ex: para real seria
centavos). Isso deixa o sistema mais preciso.

Referência: https://www.moderntreasury.com/journal/floats-dont-work-for-storing-cents

### 3.4 Separação de responsabilidades

O account service faz tanto a criação de contas consumindo
do SQS quanto os serviços de API de atuação na fila.

Uma solução mais production-ready poderia ser composta por 3 
aplicações:

* Account consumer -> exclusivamente para ler a fila e criar as contas
* Account service -> regras de negócio de manipulação de contas
e transações
* AccountBFF -> servidor de aplicação HTTP com autenticação e 
rate limiting

## 4. Testes

Para simplicidade criei testes unitários no TransactionService
e no AccountRepository, que são as classes core do sistema.

Faz sentido criar testes também no consumidor SQS e
alguns testes de integração, que não foram criados
nessa solução.

## 5. Deploy

* Para o deploy utilizar o serviço ECS da AWS, com Load Balancers
* Escalar os serviços account service, account bff e account consumer
conforme a carga, utilizando estratégias de auto scale
* Utilizar um banco de dados Postgres no RDS
* Para a pipeline, podemos rodar os testes fazer o build e
o deploy no ECS, utilizando jenkins

## 6. Observabilidade

* Actuator (/actuator/health, /actuator/metrics, /actuator/prometheus)
* Métricas customizadas (sqs_messages_processed_total, sqs_messages_errors_total)
* Logs estruturados (key=value com IDs)