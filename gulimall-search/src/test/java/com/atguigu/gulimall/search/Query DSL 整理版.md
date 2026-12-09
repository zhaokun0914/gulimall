## 一、Query DSL 整理版

### 2、Query DSL

Elasticsearch 提供一种可执行查询的 JSON 风格 DSL（domain-specific language，领域特定语言），称为 **Query DSL**。它很全面，初看复杂，学习方法是从基础示例开始。

> 补充原文提示：HTTP 客户端工具如 POSTMAN，GET 请求不能携带请求体，可以改为 POST；POST 一个 JSON 风格查询请求体到 `_search` API 也是一样的。搜索结果返回后，Elasticsearch 就完成了这次请求，不会维护任何服务端资源或结果 cursor（游标）。

### 1）基本语法格式

查询语句典型结构：

```json
{
  QUERY_NAME: {
    ARGUMENT: VALUE,
    ARGUMENT: VALUE,...
  }
}
```

如果针对某个字段，结构如下：

```json
{
  QUERY_NAME: {
    FIELD_NAME: {
      ARGUMENT: VALUE,
      ARGUMENT: VALUE,...
    }
  }
}
```

基础示例：

```json
GET bank/_search
{
  "query": {
    "match_all": {}
  },
  "from": 0,
  "size": 5,
  "sort": [
    {
      "account_number": {
        "order": "desc"
      }
    }
  ]
}
```

要点：
- `query` 定义如何查询。
- `match_all` 查询类型，代表查询所有。
- `query` 中可以组合非常多查询类型完成复杂查询。
- 除 `query` 外，还可传 `sort`、`size` 等参数改变查询结果。
- `from + size` 限定，完成分页功能。
- `sort` 排序；多字段排序时，前序字段相等则后续字段内部排序，否则以前序为准。

### 2）返回部分字段

用 `_source` 指定返回字段：

```json
GET bank/_search
{
  "query": {
    "match_all": {}
  },
  "from": 0,
  "size": 5,
  "_source": ["age", "balance"]
}
```

### 3）match【匹配查询】

- 基本类型（非字符串），精确匹配：

```json
GET bank/_search
{
  "query": {
    "match": {
      "account_number": "20"
    }
  }
}
```

返回 `account_number=20` 的记录。

- 字符串，全文检索：

```json
GET bank/_search
{
  "query": {
    "match": {
      "address": "mill"
    }
  }
}
```

查询出 `address` 中包含 `mill` 单词的所有记录；`match` 搜索字符串类型时会进行全文检索，每条记录有相关性得分。

- 字符串，多个单词（分词 + 全文检索）：

```json
GET bank/_search
{
  "query": {
    "match": {
      "address": "mill road"
    }
  }
}
```

最终查询出 `address` 中包含 `mill` 或 `road` 或 `mill road` 的所有记录，并给出相关性得分。

### 4）match_phrase【短语匹配】

原文表述：将需要匹配的值当成一个整体单词（不分词）进行检索。

```json
GET bank/_search
{
  "query": {
    "match_phrase": {
      "address": "mill road"
    }
  }
}
```

查出 `address` 中包含 `mill road` 的所有记录，并给出相关性得分。

### 5）multi_match【多字段匹配】

```json
GET bank/_search
{
  "query": {
    "multi_match": {
      "query": "mill",
      "fields": ["state", "address"]
    }
  }
}
```

`state` 或者 `address` 包含 `mill`。

### 6）bool【复合查询】

`bool` 用来做复合查询。复合语句可以合并任何其它查询语句，包括复合语句，因此可以互相嵌套，表达非常复杂的逻辑。

- `must`：必须达到 `must` 列举的所有条件。

```json
GET bank/_search
{
  "query": {
    "bool": {
      "must": [
        { "match": { "address": "mill" } },
        { "match": { "gender": "M" } }
      ]
    }
  }
}
```

- `should`：应该达到 `should` 列举的条件；达到会增加相关文档评分，并不会改变查询结果。如果 `query` 中只有 `should` 且只有一种匹配规则，那么 `should` 条件会被作为默认匹配条件而改变查询结果。

```json
GET bank/_search
{
  "query": {
    "bool": {
      "must": [
        { "match": { "address": "mill" } },
        { "match": { "gender": "M" } }
      ],
      "should": [
        { "match": { "address": "lane" } }
      ]
    }
  }
}
```

- `must_not`：必须不是指定的情况。

```json
GET bank/_search
{
  "query": {
    "bool": {
      "must": [
        { "match": { "address": "mill" } },
        { "match": { "gender": "M" } }
      ],
      "should": [
        { "match": { "address": "lane" } }
      ],
      "must_not": [
        { "match": { "email": "baluba.com" } }
      ]
    }
  }
}
```

含义：`address` 包含 `mill`，并且 `gender` 是 `M`；如果 `address` 里面有 `lane` 最好不过，但 `email` 必须不包含 `baluba.com`。

原文表格说明：

| 子句 | 描述 |
|---|---|
| `must` | 子句查询必须出现在匹配文档中，并将有助于得分。 |
| `filter` | 子句查询必须出现在匹配文档中；但不像 `must`，此查询的分数将被忽略。 |
| `should` | 子句查询应出现在匹配文档中。在布尔查询中不包含 `must` 或 `filter` 子句时，一个或多个 `should` 子句必须有相匹配的文档。匹配 `should` 条件的最小数目可通过 `minimum_should_match` 参数设置。 |
| `must_not` | 子句查询不能出现在匹配文档中。 |

### 7）filter【结果过滤】

并不是所有查询都需要产生分数，特别是那些仅用于“filtering”（过滤）的文档。为了不计算分数，Elasticsearch 会自动检查场景并优化查询执行。

```json
GET bank/_search
{
  "query": {
    "bool": {
      "must": [
        { "match": { "address": "mill" } }
      ],
      "filter": {
        "range": {
          "balance": {
            "gte": 10000,
            "lte": 20000
          }
        }
      }
    }
  }
}
```

### 8）term

原文表述：和 `match` 一样，匹配某个属性的值。全文检索字段用 `match`，其他非 `text` 字段匹配用 `term`。

原文英文提示要点：
- Avoid using the `term` query for `text` fields.
- 默认情况下，Elasticsearch 会把 `text` 字段的值作为 analysis 的一部分进行改变，这可能使 text 字段值的精确匹配变得困难。
- 要搜索 text 字段值，应改用 `match` 查询。

示例：

```json
GET bank/_search
{
  "query": {
    "bool": {
      "must": [
        {
          "term": {
            "age": {
              "value": "28"
            }
          }
        },
        {
          "match": {
            "address": "990 Mill Road"
          }
        }
      ]
    }
  }
}
```

### 9）aggregations（执行聚合）

聚合提供从数据中分组和提取数据的能力。最简单的聚合方法大致等于 SQL `GROUP BY` 和 SQL 聚合函数。在 Elasticsearch 中，可以执行搜索返回 hits（命中结果），同时返回聚合结果，把一个响应中的所有 hits 分隔开。可以执行查询和多个聚合，并在一次使用中得到各自的返回结果，使用简洁简化的 API 避免网络往返。

示例：搜索 `address` 中包含 `mill` 的所有人的年龄分布以及平均年龄，但不显示这些人的详情。

```json
GET bank/_search
{
  "query": {
    "match": {
      "address": "mill"
    }
  },
  "aggs": {
    "group_by_state": {
      "terms": {
        "field": "age"
      }
    },
    "avg_age": {
      "avg": {
        "field": "age"
      }
    }
  },
  "size": 0
}
```

- `size: 0` 不显示搜索数据。
- `aggs` 执行聚合，聚合语法如下：

```json
"aggs": {
  "aggs_name": {
    "AGG_TYPE": {}
  }
}
```

其中 `aggs_name` 是这次聚合的名字，方便展示在结果集中；`AGG_TYPE` 是聚合类型，如 `avg`、`term`、`terms`。

复杂示例 1：按照年龄聚合，并请求这些年龄段的人的平均薪资。

```json
GET bank/account/_search
{
  "query": {
    "match_all": {}
  },
  "aggs": {
    "age_avg": {
      "terms": {
        "field": "age",
        "size": 1000
      },
      "aggs": {
        "banlances_avg": {
          "avg": {
            "field": "balance"
          }
        }
      }
    }
  }
}
```

复杂示例 2：查出所有年龄分布，并且这些年龄段中 M 的平均薪资和 F 的平均薪资以及这个年龄段的总体平均薪资。

```json
GET bank/account/_search
{
  "query": {
    "match_all": {}
  },
  "aggs": {
    "age_agg": {
      "terms": {
        "field": "age",
        "size": 100
      },
      "aggs": {
        "gender_agg": {
          "terms": {
            "field": "gender.keyword",
            "size": 100
          },
          "aggs": {
            "balance_avg": {
              "avg": {
                "field": "balance"
              }
            }
          }
        },
        "balance_avg": {
          "avg": {
            "field": "balance"
          }
        }
      }
    }
  },
  "size": 1000
}
```

---

## 二、细节点清单

1. Query DSL 是 JSON 风格的领域特定语言，用于执行查询。
2. 查询语句典型结构是 `QUERY_NAME + ARGUMENT/VALUE`；字段级查询是 `QUERY_NAME + FIELD_NAME + ARGUMENT/VALUE`。
3. `query` 定义如何查询；`match_all` 代表查询所有。
4. `query` 中可组合多种查询类型完成复杂查询。
5. 除 `query` 外，可传 `sort`、`size` 等参数。
6. `from + size` 完成分页。
7. `sort` 支持多字段排序；前序字段相等时后续字段内部排序，否则以前序为准。
8. `_source` 可指定只返回部分字段，如 `["age","balance"]`。
9. `match` 对基本类型（非字符串）是精确匹配，例如 `account_number: "20"`。
10. `match` 对字符串会进行全文检索，并给出相关性得分。
11. `match` 多词时是“分词 + 全文检索”，如 `"mill road"` 会匹配包含 `mill` 或 `road` 或 `mill road` 的记录。
12. `match_phrase` 将匹配值当成一个整体单词（原文表述：不分词）进行检索，如 `"mill road"`。
13. `multi_match` 用于多字段匹配，如 `fields: ["state","address"]`。
14. `bool` 是复合查询，可嵌套其他查询，包括复合语句。
15. `must`：必须满足，并有助于得分。
16. `filter`：必须满足，但分数被忽略，适合仅过滤场景。
17. `should`：应满足，达到会增加评分，通常不改变结果；若 bool 中不包含 `must` 或 `filter`，一个或多个 `should` 子句必须有相匹配文档；可用 `minimum_should_match` 设置最小匹配数。
18. 原文还说明：如果 query 中只有 `should` 且只有一种匹配规则，`should` 条件会被作为默认匹配条件而改变查询结果。
19. `must_not`：必须不出现。
20. `filter` 不计算分数，Elasticsearch 会自动检查场景并优化查询执行；示例用 `range` 过滤 `balance` 的 `gte/lte`。
21. `term` 和 `match` 一样是匹配某个属性的值；但全文检索字段用 `match`，其他非 `text` 字段匹配用 `term`。
22. 不要对 `text` 字段使用 `term`；默认 ES 会对 text 字段做 analysis，导致 text 字段精确匹配困难；搜索 text 字段值应使用 `match`。
23. `aggregations` 聚合类似 SQL `GROUP BY` 和聚合函数。
24. 一次请求可同时返回 hits 和聚合结果，也可执行多个聚合，避免网络往返。
25. `size: 0` 表示不显示搜索数据，只返回聚合结果。
26. 聚合语法为 `aggs -> aggs_name -> AGG_TYPE`；聚合名方便展示在结果集中；类型如 `avg`、`term`、`terms`。
27. `terms` 聚合可设置 `size`，如 `1000` 或 `100`。
28. 复杂聚合可嵌套：先按 `age` 聚合，再在内部按 `gender.keyword` 聚合，并计算各层 `balance` 平均值。
29. 对 `gender` 做 terms 聚合时原文使用 `gender.keyword`。
30. 原文提示：HTTP 客户端 GET 不能携带请求体时可改 POST 到 `_search`；搜索结果返回后 ES 完成请求，不维护服务端资源或 cursor。