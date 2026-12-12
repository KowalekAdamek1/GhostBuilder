# GhostBuilder (Fabric 1.21.11)

## Budowanie przez GitHub
1. Wrzuć zawartość tego folderu do repo (razem z ukrytym folderem .github).
2. Actions -> build -> pobierz artefakt "ghostbuilder-mod".
3. W mods: plik ghostbuilder-1.0.0.jar (nie -sources) + Fabric API.

## Sterowanie (patyk w ręce)
- PPM na blok: wybiera ten blok
- Shift + PPM (albo PPM w powietrze): lista bloków
- LPM (trzymaj): maluje ghost bloki
- Shift + LPM: usuwa
- Ctrl + scroll: tryb Pędzel / Pudełko / Gumka
- G: menu, B: start/stop bota (ruszenie WSAD też zatrzymuje)

## Ograniczenia
- Bloki muszą być w ekwipunku.
- Nie stawia w powietrzu - potrzebne jest oparcie o sąsiedni blok.
- Nie pilnuje obrotu schodów, kłód itp.
- Nie stawia "słupków" pod sobą; za wysokie miejsca pominie.
