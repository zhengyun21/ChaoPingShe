# KTV 商铺列表查询为空问题排查报告

## 问题描述

点击页面上的 KTV 按钮后，没有获取到 KTV 列表数据。

---

## 排查过程

### 1. 初步分析

前端请求流程：
1. 首页点击 KTV 按钮 → 跳转 `/shop-list.html?type=2&name=KTV`
2. 前端发起请求 `/api/shop/of/type?typeId=2&current=1&x=120.149993&y=30.334229`
3. Nginx 代理 `/api` 到后端 `127.0.0.1:8085`

### 2. 关键发现

查看 Nginx access log 发现：
- 前端请求状态码为 **200**
- 响应体只有 **37 字节**（正常应有几千字节）
- 直接调用后端 API 返回：`{"success":true,"data":[]}`

### 3. 根因定位

查看后端代码 `ShopServiceImpl.java` 的 `queryShopByType` 方法：

```java
@Override
public Result queryShopByType(Integer typeId, Integer current, Double x, Double y) {
    // 前端带了坐标参数 x, y，所以走 Redis GEO 查询分支
    if (x == null || y == null) {
        // 不带坐标：走数据库查询
        Page<Shop> page = query()...;
        return Result.ok(page.getRecords());
    }

    // 带坐标：走 Redis GEO 查询
    String key = SHOP_GEO_KEY + typeId;  // key = "shop:geo:2"
    GeoResults<...> results = stringRedisTemplate.opsForGeo().search(key, ...);

    if (results == null) {
        return Result.ok(Collections.emptyList());  // 返回空列表
    }
    ...
}
```

**问题根因**：前端请求带了坐标参数 `x=120.149993, y=30.334229`，代码走的是 Redis GEO 查询分支，但 Redis 中没有商铺的 GEO 位置数据，导致返回空列表。

### 4. 解决方案

项目中提供了初始化 Redis GEO 数据的测试方法 `loadShopData()`：

```java
@Test
void loadShopData() {
    // 1.查询店铺信息
    List<Shop> list = shopService.list();
    // 2.按typeId分组
    Map<Long, List<Shop>> map = list.stream().collect(Collectors.groupingBy(Shop::getTypeId));
    // 3.写入Redis GEO
    for (Map.Entry<Long, List<Shop>> entry : map.entrySet()) {
        String key = SHOP_GEO_KEY + typeId;  // shop:geo:1, shop:geo:2, ...
        stringRedisTemplate.opsForGeo().add(key, locations);
    }
}
```

**解决方法**：在 IDEA 中执行 `HmDianPingApplicationTests.loadShopData()` 测试方法，将商铺数据写入 Redis GEO。

---

## 技术要点

1. **Redis GEO 功能**：用于存储地理位置信息，支持按距离查询
   - Key 命名：`shop:geo:{typeId}`
   - 命令：`GEOSEARCH`、`GEOADD`

2. **Nginx 代理配置**：
   ```nginx
   location /api {
       rewrite /api(/.*) $1 break;
       proxy_pass http://127.0.0.1:8085;
   }
   ```

3. **前端 axios 配置**：
   ```javascript
   axios.defaults.baseURL = "/api";
   ```

---

## 相关文件

| 文件 | 说明 |
|------|------|
| `ShopServiceImpl.java` | 商铺服务实现，包含查询逻辑 |
| `ShopController.java` | 商铺控制器 |
| `HmDianPingApplicationTests.java` | 包含 `loadShopData()` 初始化方法 |
| `RedisConstants.java` | Redis 常量定义 |
| `common.js` | 前端 axios 配置 |
| `nginx.conf` | Nginx 配置 |

---

## 问题解决状态

✅ **已解决** - 执行 `loadShopData()` 测试方法后，Redis 中会生成 `shop:geo:1`、`shop:geo:2` 等 key，商铺查询即可正常返回数据。
