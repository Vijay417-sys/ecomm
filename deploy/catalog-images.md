# Catalog photos

Local copies from [Unsplash](https://unsplash.com/license). These are illustrative photos for the demo catalog.

- [jacket.jpg](https://images.unsplash.com/photo-1551028719-00167b16eac5)
- [tshirt.jpg](https://images.unsplash.com/photo-1521572163474-6864f9cf17ab)
- [backpack.jpg](https://images.unsplash.com/photo-1553062407-98eeb64c6a62)
- [headphones.jpg](https://images.unsplash.com/photo-1505740420928-5e560c06d30e)
- [watch.jpg](https://images.unsplash.com/photo-1523275335684-37898b6baf30)
- [shoes.jpg](https://images.unsplash.com/photo-1542291026-7eec264c27ff)
- [camera.jpg](https://images.unsplash.com/photo-1516035069371-29a1b244cc32)
- [glasses.jpg](https://images.unsplash.com/photo-1511499767150-a48a237f0083)
- [chair.jpg](https://images.unsplash.com/photo-1567538096630-e0c55bd6374c)
- [lamp.jpg](https://images.unsplash.com/photo-1507473885765-e6ed057f782c)
- [perfume.jpg](https://images.unsplash.com/photo-1541643600914-78b084683601)
- [laptop.jpg](https://images.unsplash.com/photo-1496181133206-80ce9b88a853)
- [keyboard.jpg](https://images.unsplash.com/photo-1587829741301-dc798b83add3)
- [mouse.jpg](https://images.unsplash.com/photo-1527864550417-7fd91fc51a46)
- [speaker.jpg](https://images.unsplash.com/photo-1608043152269-423dbba4e7e1)
- [bag.jpg](https://images.unsplash.com/photo-1584917865442-de89df76afd3)
- [sneakers.jpg](https://images.unsplash.com/photo-1549298916-b41d501d3772)
- [mug.jpg](https://images.unsplash.com/photo-1514228742587-6b1558fcca3d)
- [plant.jpg](https://images.unsplash.com/photo-1485955900006-10f4d324d411)
- [clock.jpg](https://images.unsplash.com/photo-1563861826100-9cb868fdbe1c)
- [earbuds.jpg](https://images.unsplash.com/photo-1606220945770-b5b6c2c55bf1)
- [phone.jpg](https://images.unsplash.com/photo-1511707171634-5f897ff02aa9)
- [bottle.jpg](https://images.unsplash.com/photo-1602143407151-7111542de6e8)

The starter catalog loads on local and test startup. Set APP_SEED_CATALOG=false to opt out. It is disabled for prod, live and browser profiles. Keep DEMO- SKUs stable so the loader recognizes existing products. For databases created from the earlier baseline without price_paise, add a nullable BIGINT price_paise to products before starting with schema validation. Existing databases with a required price_paise column can keep that constraint.
