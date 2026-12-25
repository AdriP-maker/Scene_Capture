# Matemáticas Ópticas — Scene Capture

Todas las implementaciones viven en el módulo puro `:core:optics` (`io.scenecapture.core.optics`) y usan unidades explícitas en el nombre del parámetro (`Mm`, `Deg`, `Nm`, `Seconds`).

## 1. Diagonal de referencia y factor de recorte

Para el formato 35 mm / Full Frame (`36.0 × 24.0 mm`):

$$d_{35} = \sqrt{36^2 + 24^2} \approx 43.266615\ \text{mm}$$

$$\text{crop} = \frac{d_{35}}{\sqrt{w^2 + h^2}}$$

Ejemplos verificados:
- **Canon EOS R100** (`22.3 × 14.9 mm`): `diag = 26.820 mm` → `crop = 1.613`.
- **Sony α7 IV** (`35.9 × 23.9 mm`): `diag = 43.128 mm` → `crop = 1.003`.
- **APS-C 23.5 × 15.6 mm**: `diag = 28.207 mm` → `crop = 1.534`.
- **Hasselblad X2D 100C** (`43.8 × 32.9 mm`): `diag = 54.780 mm` → `crop = 0.790`.

## 2. Campo de visión (FOV)

- **Rectilíneo** (con squeeze anamórfico opcional $s_a \ge 1.0$ aplicado al eje horizontal):
  $$\text{FOV}_{\text{rect}}(d, f, s_a) = 2 \arctan\left(\frac{d \cdot s_a}{2f}\right)$$
- **Ojo de pez equidistant:** $\text{FOV} = \frac{d}{f}$ (en radianes)
- **Ojo de pez equisolid:** $\text{FOV} = 4 \arcsin\left(\frac{d}{4f}\right)$
- **Ojo de pez stereographic:** $\text{FOV} = 4 \arctan\left(\frac{d}{4f}\right)$

## 3. Círculo de confusión (CoC)

- Estándar (`STANDARD`): $c = \frac{d_{\text{sensor}}}{1500}$
- Criterio Zeiss (`ZEISS`): $c = \frac{d_{\text{sensor}}}{1730}$
- Personalizado (`cocMmOverride`): valor definido por cámara o usuario en mm.

## 4. Hiperfocal y profundidad de campo (DoF)

Modelo de lente delgada (con $f, N, c, s$ en mm y $N$ como número f):

$$H = \frac{f^2}{N \cdot c} + f$$

$$D_n = \frac{s(H - f)}{H + s - 2f}$$

$$D_f = \begin{cases} \dfrac{s(H - f)}{H - s} & \text{si } s < H \\ \infty & \text{si } s \ge H \end{cases}$$

$$\text{DoF}_{\text{total}} = D_f - D_n$$

Vector de verificación obligatorio (`f = 50 mm`, `N = 8`, `c = 0.03 mm`, `s = 5000 mm`):
- `H = 10466.67 mm`
- `Dn = 3389.38 mm`
- `Df = 9527.43 mm`

## 5. Equivalencias y adaptadores ópticos

- **Focal equivalente 35 mm:** $f_{\text{eq}} = f \cdot \text{crop}$
- **Apertura equivalente (en DoF, nunca en exposición):** $N_{\text{eq}} = N \cdot \text{crop}$
- **Adaptador óptico** (`opticalFactor` $k$, p. ej. `0.71` reductor focal o `1.4` teleconversor):
  - $f_{\text{eff}} = f \cdot k$
  - $N_{\text{eff}} = N \cdot k$

## 6. Desenfoque de fondo, difracción y distancia al sujeto

- **Disco de desenfoque en el sensor:**
  $$b = \frac{f^2}{N(s - f)} \cdot \frac{|D - s|}{D}$$
- **Difracción (disco de Airy, $\lambda = 550\ \text{nm}$):**
  $$d_{\text{Airy}} = 2.44 \cdot \lambda \cdot N$$
  Se muestra aviso cuando $d_{\text{Airy}} > c$.
- **Distancia aproximada al sujeto (por estatura proyectada):**
  $$d_{\text{sujeto}} = f\left(1 + \frac{H_{\text{real}}}{h_{\text{imagen}}}\right)$$

## 7. Mapeo del marco simulado sobre el hardware del teléfono

$$r_H = \frac{\tan(\text{FOV}_{H,\text{sim}} / 2)}{\tan(\text{FOV}_{H,\text{hw}} / 2)}, \qquad r_V = \frac{\tan(\text{FOV}_{V,\text{sim}} / 2)}{\tan(\text{FOV}_{V,\text{hw}} / 2)}$$

- Si $r_H \le 1$ y $r_V \le 1$: el encuadre simulado cabe dentro del lente físico actual (`FitsInsideHardware`).
- Si alguno supera `1`: devuelve `HardwareFovExceeded` con los grados faltantes $\max(0, \text{FOV}_{\text{sim}} - \text{FOV}_{\text{hw}})$ por eje para advertir con transparencia al usuario.
