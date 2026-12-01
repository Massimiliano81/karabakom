// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.ontology;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.util.Arrays;
import java.util.Locale;

import javax.xml.XMLConstants;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.TransformerException;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFParser;
import org.apache.jena.riot.system.ErrorHandlerFactory;
import org.karabakom.engine.exception.OntologyResourceException;
import org.karabakom.engine.exception.OntologyResourceNotFoundException;
import org.karabakom.engine.exception.UnsupportedRdfFormatException;
import org.karabakom.engine.internal.ClasspathLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Loads one classpath RDF document into an independent in-memory Jena model.
 *
 * <p>This is the resource access boundary of the Semantic Engine. It understands
 * Turtle, RDF/XML and N-Triples, but has no knowledge of ontology vendors, catalogs,
 * import resolution or reasoning. In particular, {@code owl:imports} is retained
 * as data and never followed. Future resolvers can compose separate calls.
 *
 * <p>Only local file URLs and JARs backed by local file URLs are opened. The
 * class loader itself is a trusted dependency: it must perform local lookup and
 * must not execute network operations in {@code getResource}. Remote classpaths
 * and custom network-backed class loaders are outside this contract.
 *
 * <p>Parsing receives streams rather than locations. RDF/XML is buffered and
 * checked with a hardened JDK XML parser before Jena receives RDF/XML. All
 * DOCTYPE declarations are rejected, including internal DTDs, to prevent external
 * entity or DTD access independently of Jena's XML parser configuration. This
 * requires additional memory proportional to the XML document size. No global
 * Jena registries or JVM XML properties are changed.
 *
 * <p>Streams are closed before returning. Failed loads close their partial model;
 * successful loads transfer ownership to the caller, who must call
 * {@link Model#close()}. The loader retains no models and can be shared between
 * threads if its class loader supports concurrent lookup. Returned models are
 * independent and their thread safety is the caller's responsibility.
 */
public final class OntologyResourceLoader {
    private static final Logger LOG = LoggerFactory.getLogger(OntologyResourceLoader.class);
    private final ClassLoader classLoader;

    /**
     * Uses the class loader that defined this component.
     */
    public OntologyResourceLoader() {
        this(OntologyResourceLoader.class.getClassLoader());
    }

    /**
     * Uses a caller-supplied local class loader without taking ownership of it.
     *
     * @param classLoader trusted class loader performing only local lookup
     * @throws IllegalArgumentException if the class loader is null
     */
    public OntologyResourceLoader(ClassLoader classLoader) {
        if (classLoader == null) {
            throw new IllegalArgumentException("Class loader must not be null");
        }
        this.classLoader = classLoader;
    }

    /**
     * Loads a resource using its extension and a stable synthetic base IRI.
     *
     * @param resourcePath classpath-root-relative path, optionally starting with /
     * @return a new model that the caller must close
     * @throws IllegalArgumentException if the path is invalid
     * @throws UnsupportedRdfFormatException if its extension is unsupported
     * @throws OntologyResourceNotFoundException if the resource is missing
     * @throws OntologyResourceException if local access or parsing fails
     */
    public Model load(String resourcePath) {
        String path = validatePath(resourcePath);
        return load(path, detectLanguage(path), defaultBase(path));
    }

    /**
     * Loads a resource using an explicit syntax and a stable synthetic base IRI.
     *
     * @param resourcePath classpath-root-relative path, optionally starting with /
     * @param language Turtle, RDF/XML or N-Triples; overrides the extension
     * @return a new model that the caller must close
     * @throws IllegalArgumentException if the path or language is invalid
     * @throws UnsupportedRdfFormatException if the syntax is unsupported
     * @throws OntologyResourceNotFoundException if the resource is missing
     * @throws OntologyResourceException if local access or parsing fails
     */
    public Model load(String resourcePath, Lang language) {
        String path = validatePath(resourcePath);
        return load(path, language, defaultBase(path));
    }

    /**
     * Loads a resource with extension detection and an explicit base IRI.
     *
     * @param resourcePath classpath-root-relative path, optionally starting with /
     * @param baseIri absolute base IRI for resolving relative references
     * @return a new model that the caller must close
     * @throws IllegalArgumentException if the path or base IRI is invalid
     * @throws UnsupportedRdfFormatException if its extension is unsupported
     * @throws OntologyResourceNotFoundException if the resource is missing
     * @throws OntologyResourceException if local access or parsing fails
     */
    public Model load(String resourcePath, String baseIri) {
        String path = validatePath(resourcePath);
        return load(path, detectLanguage(path), baseIri);
    }

    /**
     * Loads one document with explicit syntax and base IRI.
     *
     * <p>The base identifies RDF terms only; it is never dereferenced. In-document
     * base declarations retain their standard RDF syntax semantics.
     *
     * @param resourcePath classpath-root-relative path, optionally starting with /
     * @param language Turtle, RDF/XML or N-Triples; overrides the extension
     * @param baseIri absolute base IRI for resolving relative references
     * @return a new model that the caller must close
     * @throws IllegalArgumentException if any parameter is null or invalid
     * @throws UnsupportedRdfFormatException if the syntax is unsupported
     * @throws OntologyResourceNotFoundException if the resource is missing
     * @throws OntologyResourceException if local access or parsing fails
     */
    public Model load(String resourcePath, Lang language, String baseIri) {
        String path = validatePath(resourcePath);
        validateLanguage(language);
        validateBase(baseIri);
        return parse(path, language, baseIri, resource(path));
    }

    /** Catalog mappings own their targets. A different JAR cannot supply a missing document
     * by placing an identically named resource on the application classpath. */
    Model loadResolved(ResolvedOntologyResource resolved) {
        String path = validatePath(resolved.resourcePath());
        URL actual = resource(path);
        String catalog = resolved.sourceCatalogPath();
        try {
            var origins = classLoader.getResources(catalog);
            URL origin = origins.hasMoreElements() ? origins.nextElement() : classLoader.getResource(catalog);
            while (origins.hasMoreElements()) {
                if (!origins.nextElement().toExternalForm().equals(origin.toExternalForm())) {
                    throw new OntologyResourceException("Ambiguous declaring catalog: " + catalog);
                }
            }
            if (origin == null) {
                throw new OntologyResourceNotFoundException("Missing declaring catalog: " + catalog);
            }
            String catalogSuffix = new URI(null, null, "/" + catalog, null).toASCIIString();
            String targetSuffix = new URI(null, null, "/" + path, null).toASCIIString();
            String location = origin.toURI().toASCIIString();
            String target = actual.toURI().toASCIIString();
            if (!location.endsWith(catalogSuffix) || !target.equals(
                    location.substring(0, location.length() - catalogSuffix.length()) + targetSuffix)) {
                throw new OntologyResourceNotFoundException("Missing resource " + path + " in artifact owning " + catalog);
            }
        } catch (IOException | URISyntaxException e) {
            throw new OntologyResourceException("Cannot resolve local target of " + catalog, e);
        }
        return parse(path, resolved.language().orElseGet(() -> detectLanguage(path)), resolved.baseIri(), actual);
    }

    private Model parse(String path, Lang language, String baseIri, URL resource) {
        Model model = ModelFactory.createDefaultModel();
        boolean success = false;
        try {
            // Complete stream closure before transferring ownership of the model.
            try (InputStream input = openLocal(resource)) {
                InputStream rdf = input;
                if (Lang.RDFXML.equals(language)) {
                    byte[] bytes = input.readAllBytes();
                    rdf = new ByteArrayInputStream(validatedXml(bytes));
                }
                RDFParser.create().source(rdf).lang(language).base(baseIri)
                        .checking(true).errorHandler(ErrorHandlerFactory.errorHandlerStrict)
                        .parse(model);
            }
            LOG.debug("Loaded RDF resource {} as {} ({} statements)", path, language, model.size());
            success = true;
            return model;
        } catch (IOException | SAXException | ParserConfigurationException | TransformerException | RuntimeException e) {
            throw new OntologyResourceException("Failed to load RDF resource: " + path, e);
        } finally {
            if (!success) {
                model.close();
            }
        }
    }

    /** Rejects ambiguous paths and URI-like input before consulting the class loader. */
    private static String validatePath(String path) {
        if (path == null || path.isBlank() || !path.equals(path.strip())) {
            throw new IllegalArgumentException("Resource path must be non-blank with no surrounding whitespace");
        }
        String normalized = path.startsWith("/") ? path.substring(1) : path;
        if (normalized.contains(":") || normalized.contains("\\")
                || normalized.contains("?") || normalized.contains("#")
                || normalized.chars().anyMatch(Character::isISOControl)
                || Arrays.stream(normalized.split("/", -1))
                        .anyMatch(segment -> segment.isEmpty() || segment.equals(".") || segment.equals(".."))) {
            throw new IllegalArgumentException("Resource path must name a classpath document: " + path);
        }
        return normalized;
    }

    /** Opens a local configuration resource with the same path and URL restrictions as
     * RDF loading. The caller owns the stream and must close it after parsing. */
    public InputStream openLocalResource(String path) throws IOException {
        return openLocal(resource(validatePath(path)));
    }

    private URL resource(String path) {
        URL url;
        try {
            url = ClasspathLocation.unique(classLoader, path, OntologyResourceException::new);
        } catch (IOException e) {
            throw new OntologyResourceException("Cannot locate resource: " + path, e);
        }
        if (url == null) throw new OntologyResourceNotFoundException("Classpath resource not found: " + path);
        return url;
    }

    private static void validateLanguage(Lang language) {
        if (language == null) {
            throw new IllegalArgumentException("RDF language must not be null");
        }
        if (!Lang.TURTLE.equals(language) && !Lang.RDFXML.equals(language) && !Lang.NTRIPLES.equals(language)) {
            throw new UnsupportedRdfFormatException("Unsupported RDF language: " + language);
        }
    }

    private static Lang detectLanguage(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".ttl")) {
            return Lang.TURTLE;
        }
        if (lower.endsWith(".rdf") || lower.endsWith(".owl") || lower.endsWith(".xml")) {
            return Lang.RDFXML;
        }
        if (lower.endsWith(".nt")) {
            return Lang.NTRIPLES;
        }
        throw new UnsupportedRdfFormatException("Unsupported RDF resource extension: " + path);
    }

    private static void validateBase(String baseIri) {
        try {
            if (baseIri == null || !new URI(baseIri).isAbsolute()) {
                throw new IllegalArgumentException("Base IRI must be absolute and non-null");
            }
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid base IRI: " + baseIri, e);
        }
    }

    /** Uses a hierarchical, non-dereferenced base independent of filesystem and JAR locations. */
    private static String defaultBase(String path) {
        try {
            return new URI("https", "classpath.invalid", "/" + path, null).toASCIIString();
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid resource path: " + path, e);
        }
    }

    /** Checks both the outer URL and the JAR backing URL before opening a stream. */
    private static InputStream openLocal(URL url) throws IOException {
        URLConnection connection;
        if (isLocalFile(url)) {
            connection = url.openConnection();
        } else if ("jar".equals(url.getProtocol())) {
            connection = url.openConnection();
            if (!(connection instanceof JarURLConnection jar) || !isLocalFile(jar.getJarFileURL())) {
                throw new IOException("Only locally backed JAR resources are supported");
            }
        } else {
            throw new IOException("Only local file and JAR resources are supported");
        }
        // Do not retain JAR handles after a caller closes its class loader.
        connection.setUseCaches(false);
        return connection.getInputStream();
    }

    private static boolean isLocalFile(URL url) {
        return "file".equals(url.getProtocol()) && (url.getAuthority() == null || url.getAuthority().isEmpty())
                && !url.getPath().startsWith("//");
    }

    /**
     * Validates XML bytes without DTDs, external entities, schemas or XInclude.
     * Unsupported security settings fail the load rather than weakening policy.
     */
    private static byte[] validatedXml(byte[] bytes)
            throws ParserConfigurationException, SAXException, IOException, TransformerException {
        var factory = DocumentBuilderFactory.newDefaultInstance();
        factory.setNamespaceAware(true);
        factory.setXIncludeAware(false);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var reader = factory.newDocumentBuilder();
        reader.setEntityResolver((publicId, systemId) -> {
            throw new SAXException("External XML resources are forbidden");
        });
        reader.setErrorHandler(new DefaultHandler() {
            @Override
            public void error(SAXParseException e) throws SAXException {
                throw e;
            }

            @Override
            public void fatalError(SAXParseException e) throws SAXException {
                throw e;
            }
        });
        var document = reader.parse(new InputSource(new ByteArrayInputStream(bytes)));
        var root = document.getDocumentElement();
        String xsi = XMLConstants.W3C_XML_SCHEMA_INSTANCE_NS_URI;
        // Schema location hints on the RDF wrapper have no RDF meaning. Ignore only
        // these attributes, preserving strict Jena diagnostics for everything else.
        if (!org.apache.jena.vocabulary.RDF.getURI().equals(root.getNamespaceURI())
                || !"RDF".equals(root.getLocalName())
                || !(root.hasAttributeNS(xsi,"schemaLocation") || root.hasAttributeNS(xsi,"noNamespaceSchemaLocation"))) {
            return bytes;
        }
        root.removeAttributeNS(xsi,"schemaLocation");
        root.removeAttributeNS(xsi,"noNamespaceSchemaLocation");
        var transformer = TransformerFactory.newDefaultInstance();
        transformer.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING,true);
        transformer.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");
        transformer.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET,"");
        var output = new java.io.ByteArrayOutputStream();
        transformer.newTransformer().transform(new DOMSource(document),new StreamResult(output));
        return output.toByteArray();
    }
}
