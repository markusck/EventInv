# EventInv (Paper 1.21.10, Java 21)

## Derleme (bilgisayarda)
1. JDK 21 kur.
2. Maven kur.
3. Bu klasörde terminal aç.
4. `mvn package` yaz.
5. JAR: `target/EventInv-1.0.0.jar`

## Derleme (GitHub ile, kurulumsuz)
1. GitHub'da yeni depo aç.
2. Klasörün İÇİNDEKİLERİ yükle (`.github` dahil).
3. Actions sekmesini aç.
4. `build` işini aç.
5. `EventInv` dosyasını indir.

## Kurulum
1. WorldEdit ve WorldGuard'ın 1.21.10 sürümünü `plugins` klasörüne koy.
2. EventInv JAR'ını da koy.
3. Sunucuyu yeniden başlat (`/reload` kullanma).

## Kullanım
1. Hub'da `/eventinv sethub`.
2. `//wand` ile iki köşe seç.
3. `/eventinv create arena` (WorldGuard bölgesi için: `/eventinv create arena <wgBolge>`).
4. `/eventinv edit arena` ile kiti düzenle (veya `/eventinv set arena`: envanterini kit yapar).
5. `/eventinv menu` ile ayarlar.

## Davranış
- Bölgedeyken: eşya atma/alma, blok koyma/kırma, blok ve varlık kullanma, sandık açma, trident atma ve izinsiz komutlar kapalıdır.
- "Ölümde eşyaları koru" kapalıysa doğunca kit yenilenir. Normal envanter her durumda korunur.
- "Çıkışta geri yükle" kapalıysa geri yükleme sonraki girişte yapılır.
- Bölge dışında doğan oyuncuya normal envanteri verilir; içeride tutmak için `setrespawn`.
- `eventinv.bypass` iznine sahip olanlar etkilenmez.

## Veri
- `plugins/EventInv/backups/`: bekleyen gerçek envanterler. SİLME.
- `plugins/EventInv/history/`: oyuncu başına son geri yüklenen yedek.

## Sınırlar
- Envanteri yöneten başka eklentiler (Multiverse-Inventories vb.) çakışabilir.
- Disk bozulmasına karşı sunucu yedeği al.

## Canlıya almadan test
Boş test sunucusunda dene: giriş/çıkış, ölüm, ölü ekranında çıkma, ışınlanma, bölgede /stop, sunucu sürecini zorla kapatma, iki oyuncu.
