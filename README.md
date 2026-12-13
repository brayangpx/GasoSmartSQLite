hello by jotaro

## Recorrido y tiempo de visita

**Ir con Google Maps** abre la ruta. Con el permiso de ubicación precisa, GazoSmart registra la llegada y la salida en el perfil activo. La notificación de detección permite detener el seguimiento.

En **Perfiles y vehículos → Cronómetro en Google Maps**, activa **Ventana flotante del cronómetro** y concede **Mostrar sobre otras apps** para verla durante el recorrido. El seguimiento por GPS funciona también con la ventana apagada. Los botones **Llegué** y **Salí** permiten guardar la visita a mano.

En **Inicio → Mis visitas** puedes consultar el historial del perfil activo. El detalle de cada gasolinera y las comparaciones muestran tu última visita o, si tienes varias, el tiempo habitual basado en su mediana.

## Menor costo total desde el gesto

1. Agrega `ORS_API_KEY=tu_clave` al `local.properties` de la raíz, o define la variable de entorno `ORS_API_KEY` antes de compilar. Obtén la clave en [openrouteservice](https://openrouteservice.org/). La clave se incorpora a esta compilación para pruebas locales.
2. En **Perfiles y vehículos**, registra el **combustible**, el rendimiento y los **litros habituales de carga** del vehículo activo.
3. Para contar el desvío, usa **Elegir destino** o **Cambiar destino** en **Inicio → Viaje actual**. Busca una dirección o elige un punto en el mapa. Puedes usarlo solo en el viaje actual o guardarlo como favorito.
4. Agita el teléfono y elige **Carga + traslado**. GazoSmart usa la ubicación del teléfono y requiere conexión a internet para calcular el recorrido por carretera antes de abrir Google Maps.

También puedes hacer la misma comparación en **Recomendaciones → Menor costo total** o **Calculadora → Costo por carretera**. Ahí puedes ajustar los litros para esa consulta y revisar el costo de carga y traslado. En la Calculadora, **Desvío manual** compara ida y vuelta usando el desvío registrado en las gasolineras manuales.
