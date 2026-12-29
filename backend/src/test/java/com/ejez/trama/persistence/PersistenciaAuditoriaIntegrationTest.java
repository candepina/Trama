package com.ejez.trama.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class PersistenciaAuditoriaIntegrationTest {

    @Autowired
    private AuditoriaRepository auditoriaRepository;

    @Autowired
    private DocumentoProcesadoRepository documentoProcesadoRepository;

    @Autowired
    private HallazgoRepository hallazgoRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @SuppressWarnings("unchecked")
    void deberiaPersistirYRecuperarAuditoriaConJsonbYPrecisionNumeric19_6() {
        AuditoriaEntity auditoria = crearAuditoriaFicticiaCompleta();

        AuditoriaEntity guardada = auditoriaRepository.save(auditoria);
        entityManager.flush();
        UUID auditoriaId = guardada.getId();
        assertThat(auditoriaId).isNotNull();

        entityManager.clear();

        AuditoriaEntity recuperada = auditoriaRepository.findById(auditoriaId).orElseThrow();
        assertThat(recuperada.getTipoComprobante()).isEqualTo(TipoComprobante.MERCADERIA_FACTURA_A);
        assertThat(recuperada.getVeredictoGlobal()).isEqualTo(VeredictoGlobal.NO_APROBADO);
        assertThat(recuperada.getProveedorCuit()).isEqualTo("30000000007");
        assertThat(recuperada.isProveedorValidadoPorRespaldo()).isFalse();
        assertThat(recuperada.getMoneda()).isEqualTo("ARS");
        assertThat(recuperada.getCantidadOcs()).isEqualTo(1);
        assertThat(recuperada.getCantidadRemitos()).isEqualTo(1);
        assertThat(recuperada.getCantidadHallazgos()).isEqualTo(1);
        assertThat(recuperada.getFechaAuditoria()).isEqualTo(Instant.parse("2026-12-26T19:30:00Z"));

        List<DocumentoProcesadoEntity> documentos =
                documentoProcesadoRepository.findByAuditoriaId(auditoriaId);
        assertThat(documentos).hasSize(1);
        DocumentoProcesadoEntity doc = documentos.getFirst();
        assertThat(doc.getRol()).isEqualTo(RolDocumento.FACTURA_A);
        assertThat(doc.getArchivo()).isEqualTo("FA-A-0001-00000050.pdf");
        assertThat(doc.getPuntoVenta()).isEqualTo("0001");
        assertThat(doc.getNumeroDocumento()).isEqualTo("00000050");
        assertThat(doc.getOcsReferenciadas()).containsExactly("OC-0100");
        assertThat(doc.getRemitosReferenciados()).containsExactly("REM-0001-00000020");

        Map<String, Object> payload = doc.getPayloadExtraido();
        assertThat(payload).isNotNull();
        assertThat(payload.get("rol_documento")).isEqualTo("FACTURA_A");
        assertThat(payload).containsKey("estado_cabecera");
        assertThat(payload.get("estado_cabecera")).isNull();

        Map<String, Object> proveedor = (Map<String, Object>) payload.get("proveedor");
        assertThat(proveedor.get("cuit")).isEqualTo("30-00000000-7");
        assertThat(proveedor.get("razon_social")).isEqualTo("Proveedor Ejemplo S.A.");

        List<Map<String, Object>> items = (List<Map<String, Object>>) payload.get("items");
        assertThat(items).hasSize(1);
        assertThat(items.getFirst().get("codigo_proveedor")).isEqualTo("COD-01");
        assertThat(items.getFirst().get("subtotal_linea")).isEqualTo("10.000,00");

        List<HallazgoEntity> hallazgos = hallazgoRepository.findByAuditoriaId(auditoriaId);
        assertThat(hallazgos).hasSize(1);
        HallazgoEntity hallazgo = hallazgos.getFirst();
        assertThat(hallazgo.getCodigoHallazgo()).isEqualTo(CodigoHallazgo.DESVIO_PRECIO);
        assertThat(hallazgo.getImpactoVeredicto()).isEqualTo(ImpactoVeredicto.NO_APROBADO);
        assertThat(hallazgo.getCodigoProveedor()).isEqualTo("COD-01");
        assertThat(hallazgo.getCampo()).isEqualTo("precio_unitario");
        assertThat(hallazgo.getValorOc()).isEqualTo("10000.000000");
        assertThat(hallazgo.getValorRemito()).isNull();
        assertThat(hallazgo.getValorFactura()).isEqualTo("8765.432109");
        assertThat(hallazgo.getDiferenciaAbsoluta())
                .isEqualByComparingTo(new BigDecimal("-1234.567891"));
        assertThat(hallazgo.getDiferenciaPorcentual())
                .isEqualByComparingTo(new BigDecimal("-12.35"));
        assertThat(hallazgo.getMensajeFactual()).contains("COD-01");

        assertThat(
                        auditoriaRepository.existsFacturaRegistrada(
                                "30000000007",
                                TipoComprobante.MERCADERIA_FACTURA_A,
                                RolDocumento.FACTURA_A,
                                "0001",
                                "00000050"))
                .isTrue();
        assertThat(
                        auditoriaRepository.existsFacturaRegistrada(
                                "30000000007",
                                TipoComprobante.MERCADERIA_FACTURA_A,
                                RolDocumento.FACTURA_A,
                                "0001",
                                "99999999"))
                .isFalse();

        assertThat(doc.toString()).doesNotContain("Proveedor Ejemplo S.A.");
        assertThat(recuperada.toString()).contains(auditoriaId.toString());
        assertThat(hallazgo.toString()).contains("DESVIO_PRECIO");
    }

    @Test
    void deberiaEliminarDocumentosYHallazgosEnCascadaAlBorrarAuditoriaPorSqlNativo() {
        AuditoriaEntity guardada = auditoriaRepository.save(crearAuditoriaFicticiaCompleta());
        entityManager.flush();
        UUID auditoriaId = guardada.getId();

        Number docsAntes =
                (Number)
                        entityManager
                                .createNativeQuery(
                                        "SELECT COUNT(*) FROM documentos_procesados WHERE auditoria_id = :id")
                                .setParameter("id", auditoriaId)
                                .getSingleResult();
        Number hallazgosAntes =
                (Number)
                        entityManager
                                .createNativeQuery(
                                        "SELECT COUNT(*) FROM hallazgos WHERE auditoria_id = :id")
                                .setParameter("id", auditoriaId)
                                .getSingleResult();
        assertThat(docsAntes.longValue()).isEqualTo(1L);
        assertThat(hallazgosAntes.longValue()).isEqualTo(1L);

        int eliminadas =
                entityManager
                        .createNativeQuery("DELETE FROM auditorias WHERE id = :id")
                        .setParameter("id", auditoriaId)
                        .executeUpdate();
        assertThat(eliminadas).isEqualTo(1);

        entityManager.clear();

        Number docsDespues =
                (Number)
                        entityManager
                                .createNativeQuery(
                                        "SELECT COUNT(*) FROM documentos_procesados WHERE auditoria_id = :id")
                                .setParameter("id", auditoriaId)
                                .getSingleResult();
        Number hallazgosDespues =
                (Number)
                        entityManager
                                .createNativeQuery(
                                        "SELECT COUNT(*) FROM hallazgos WHERE auditoria_id = :id")
                                .setParameter("id", auditoriaId)
                                .getSingleResult();

        assertThat(docsDespues.longValue()).isZero();
        assertThat(hallazgosDespues.longValue()).isZero();
        assertThat(auditoriaRepository.findById(auditoriaId)).isEmpty();
    }

    private AuditoriaEntity crearAuditoriaFicticiaCompleta() {
        AuditoriaEntity auditoria = new AuditoriaEntity();
        auditoria.setFechaAuditoria(Instant.parse("2026-12-26T19:30:00Z"));
        auditoria.setTipoComprobante(TipoComprobante.MERCADERIA_FACTURA_A);
        auditoria.setVeredictoGlobal(VeredictoGlobal.NO_APROBADO);
        auditoria.setProveedorCuit("30000000007");
        auditoria.setProveedorValidadoPorRespaldo(false);
        auditoria.setMoneda("ARS");
        auditoria.setCantidadOcs(1);
        auditoria.setCantidadRemitos(1);
        auditoria.setCantidadHallazgos(1);

        DocumentoProcesadoEntity documento = new DocumentoProcesadoEntity();
        documento.setRol(RolDocumento.FACTURA_A);
        documento.setArchivo("FA-A-0001-00000050.pdf");
        documento.setPuntoVenta("0001");
        documento.setNumeroDocumento("00000050");
        documento.setOcsReferenciadas(List.of("OC-0100"));
        documento.setRemitosReferenciados(List.of("REM-0001-00000020"));

        Map<String, Object> proveedorJson = new LinkedHashMap<>();
        proveedorJson.put("cuit", "30-00000000-7");
        proveedorJson.put("razon_social", "Proveedor Ejemplo S.A.");

        Map<String, Object> itemJson = new LinkedHashMap<>();
        itemJson.put("tipo_fila_extraida", "ITEM_REPUESTO");
        itemJson.put("codigo_proveedor", "COD-01");
        itemJson.put("subtotal_linea", "10.000,00");

        Map<String, Object> payloadJson = new LinkedHashMap<>();
        payloadJson.put("rol_documento", "FACTURA_A");
        payloadJson.put("estado_cabecera", null);
        payloadJson.put("proveedor", proveedorJson);
        payloadJson.put("items", List.of(itemJson));
        documento.setPayloadExtraido(payloadJson);

        HallazgoEntity hallazgo = new HallazgoEntity();
        hallazgo.setCodigoHallazgo(CodigoHallazgo.DESVIO_PRECIO);
        hallazgo.setImpactoVeredicto(ImpactoVeredicto.NO_APROBADO);
        hallazgo.setCodigoProveedor("COD-01");
        hallazgo.setCampo("precio_unitario");
        hallazgo.setValorOc("10000.000000");
        hallazgo.setValorRemito(null);
        hallazgo.setValorFactura("8765.432109");
        hallazgo.setDiferenciaAbsoluta(new BigDecimal("-1234.567891"));
        hallazgo.setDiferenciaPorcentual(new BigDecimal("-12.35"));
        hallazgo.setMensajeFactual(
                "Diferencia ficticia de precio unitario para COD-01 fuera de tolerancia.");

        auditoria.agregarDocumento(documento);
        auditoria.agregarHallazgo(hallazgo);
        return auditoria;
    }
}
