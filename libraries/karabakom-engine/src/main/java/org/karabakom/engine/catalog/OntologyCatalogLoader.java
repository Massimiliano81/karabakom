// SPDX-License-Identifier: Apache-2.0
package org.karabakom.engine.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.karabakom.engine.exception.OntologyCatalogException;
import org.karabakom.engine.exception.OntologyCatalogNotFoundException;
import org.karabakom.engine.internal.ClasspathLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Loads a strict, local subset of OASIS XML Catalogs into immutable snapshots.
 *
 * <p>Supported directives are {@code catalog}, {@code uri} and
 * {@code nextCatalog} in the OASIS namespace. Relative {@code xml:base} is
 * supported on these elements. The {@code prefer} attribute is validated but
 * does not affect URI-only matching; {@code id} is accepted as XML metadata.
 * Every other directive or attribute is rejected, including rewrite and
 * delegation rules, rather than silently losing its semantics.
 *
 * <p>The JDK Catalog API was evaluated but does not enumerate declarations and
 * provenance, and permits invalid entries to be ignored. This component instead
 * uses the standard JDK DOM parser with strict structural validation. DTDs,
 * external entities, schemas, XInclude and automatic XML catalogs are disabled.
 * No JVM-wide parser settings are changed.
 *
 * <p>Resource references must be relative URI paths that stay within the logical
 * classpath root. They are resolved against the declaring catalog, independently
 * of whether it resides in a directory or JAR. Only local file URLs and locally
 * backed JAR URLs are opened. As with the RDF loader, the supplied class loader
 * is trusted to perform local lookup; arbitrary class loader code cannot be
 * sandboxed here. Mapped RDF targets are not opened or checked for existence.
 *
 * <p>All referenced catalogs are loaded eagerly. Active-path cycle detection
 * distinguishes cycles from shared descendants, and nesting is limited to 128
 * catalogs to bound recursion. Every stream is closed before return or failure.
 * State is confined to each call, so instances can be shared if their class
 * loader supports concurrent lookup. The class loader remains caller-owned.
 */
public final class OntologyCatalogLoader {
    private static final String NAMESPACE = "urn:oasis:names:tc:entity:xmlns:xml:catalog";
    private static final Logger LOG = LoggerFactory.getLogger(OntologyCatalogLoader.class);
    private final ClassLoader classLoader;

    /** Creates a loader using the class loader that defined this component. */
    public OntologyCatalogLoader() {
        this(OntologyCatalogLoader.class.getClassLoader());
    }

    /**
     * Creates a loader with a trusted local class loader.
     * @param classLoader class loader used for catalog lookup, never closed here
     * @throws IllegalArgumentException if the class loader is null
     */
    public OntologyCatalogLoader(ClassLoader classLoader) {
        if (classLoader == null) {
            throw new IllegalArgumentException("Class loader must not be null");
        }
        this.classLoader = classLoader;
    }

    /**
     * Loads a catalog and all its local alternative catalogs.
     * @param resourcePath classpath-root-relative path, optionally starting with /
     * @return immutable snapshot with effective mappings and declaration provenance
     * @throws IllegalArgumentException if the input path is null or invalid
     * @throws OntologyCatalogNotFoundException if any required catalog is missing
     * @throws OntologyCatalogException if parsing, validation, access or cycle checks fail
     */
    public OntologyCatalog load(String resourcePath) {
        return loadSelected(List.of(validatePath(resourcePath)));
    }

    /** Combines explicitly named local catalogs in lexical order, visiting shared catalogs once. */
    public OntologyCatalog loadSelected(List<String> resourcePaths) {
        if (resourcePaths.isEmpty()) throw new IllegalArgumentException("Select at least one catalog");
        var state = new LoadState();
        resourcePaths.stream().map(OntologyCatalogLoader::validatePath).distinct().sorted()
                .forEach(path -> visit(path, state));
        var catalog = new OntologyCatalog(state.entries, new ArrayList<>(state.visited));
        LOG.debug("Loaded catalog {} with {} effective mappings from {} catalogs",
                resourcePaths, catalog.entries().size(), catalog.sourceCatalogs().size());
        return catalog;
    }

    /** Visits local mappings before alternatives, regardless of nextCatalog placement. */
    private void visit(String path, LoadState state) {
        if (state.active.contains(path)) {
            throw new OntologyCatalogException("Cyclic catalog reference: " + state.active + " -> " + path);
        }
        if (state.visited.contains(path)) {
            return;
        }
        if (state.active.size() >= 128) {
            throw new OntologyCatalogException("Catalog nesting exceeds 128 at: " + path);
        }
        state.active.add(path);
        state.visited.add(path);
        try {
            Element root;
            try (InputStream input = open(path)) {
                root = parse(input);
            }
            requireElement(root, "catalog");
            validateAttributes(root, Set.of("prefer", "id"));
            if (root.hasAttribute("prefer") && !Set.of("public", "system").contains(root.getAttribute("prefer"))) {
                throw new OntologyCatalogException("Invalid catalog preference in " + path);
            }
            URI base = elementBase(root, new URI("classpath", null, "/" + path, null));
            List<String> alternatives = new ArrayList<>();
            for (Node node = root.getFirstChild(); node != null; node = node.getNextSibling()) {
                if (!(node instanceof Element element)) {
                    validateNonElement(node);
                    continue;
                }
                String kind = element.getLocalName();
                requireElement(element, kind);
                if (!"uri".equals(kind) && !"nextCatalog".equals(kind)) {
                    throw new OntologyCatalogException("Unsupported catalog directive: " + element.getTagName());
                }
                validateAttributes(element, "uri".equals(kind) ? Set.of("name", "uri", "id") : Set.of("catalog", "id"));
                for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
                    validateNonElement(child);
                }
                URI entryBase = elementBase(element, base);
                if ("uri".equals(kind)) {
                    String iri = required(element, "name");
                    OntologyCatalog.validateIri(iri);
                    String target = referencePath(entryBase, required(element, "uri"));
                    state.entries.add(new OntologyCatalogEntry(iri, target, path));
                } else {
                    alternatives.add(referencePath(entryBase, required(element, "catalog")));
                }
            }
            // Parsing closes the stream before recursion, avoiding a chain of open JAR handles.
            for (String alternative : alternatives) {
                visit(alternative, state);
            }
        } catch (OntologyCatalogException e) {
            throw e;
        } catch (IOException | SAXException | ParserConfigurationException | URISyntaxException | IllegalArgumentException e) {
            throw new OntologyCatalogException("Failed to load catalog: " + path, e);
        } finally {
            state.active.remove(path);
        }
    }

    /** Parses from bytes only; unsupported hardening settings fail the load. */
    private static Element parse(InputStream input)
            throws ParserConfigurationException, SAXException, IOException {
        var factory = DocumentBuilderFactory.newDefaultInstance();
        factory.setNamespaceAware(true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature(XMLConstants.USE_CATALOG, false);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var builder = factory.newDocumentBuilder();
        builder.setEntityResolver((publicId, systemId) -> {
            throw new SAXException("External XML resources are forbidden");
        });
        builder.setErrorHandler(new DefaultHandler() {
            @Override
            public void error(SAXParseException e) throws SAXException {
                throw e;
            }

            @Override
            public void fatalError(SAXParseException e) throws SAXException {
                throw e;
            }
        });
        return builder.parse(input).getDocumentElement();
    }

    private static void requireElement(Element element, String localName) {
        if (!NAMESPACE.equals(element.getNamespaceURI()) || !localName.equals(element.getLocalName())) {
            throw new OntologyCatalogException("Invalid catalog element: " + element.getTagName());
        }
    }

    /** Rejects unknown attributes rather than silently dropping their semantics. */
    private static void validateAttributes(Element element, Set<String> allowed) {
        var attributes = element.getAttributes();
        for (int i = 0; i < attributes.getLength(); i++) {
            Node attribute = attributes.item(i);
            String namespace = attribute.getNamespaceURI();
            if (XMLConstants.XMLNS_ATTRIBUTE_NS_URI.equals(namespace)
                    || (XMLConstants.XML_NS_URI.equals(namespace) && "base".equals(attribute.getLocalName()))) {
                continue;
            }
            if (namespace != null || !allowed.contains(attribute.getNodeName())) {
                throw new OntologyCatalogException("Unsupported catalog attribute: " + attribute.getNodeName());
            }
        }
    }

    private static String required(Element element, String attribute) {
        String value = element.getAttribute(attribute);
        if (value.isBlank()) {
            throw new OntologyCatalogException("Missing or blank " + attribute + " on " + element.getTagName());
        }
        return value;
    }

    private static void validateNonElement(Node node) {
        if (node.getNodeType() == Node.COMMENT_NODE
                || ((node.getNodeType() == Node.TEXT_NODE || node.getNodeType() == Node.CDATA_SECTION_NODE)
                    && node.getTextContent().isBlank())) {
            return;
        }
        throw new OntologyCatalogException("Unexpected catalog content: " + node.getNodeName());
    }

    private static URI elementBase(Element element, URI inherited) {
        return element.hasAttributeNS(XMLConstants.XML_NS_URI, "base")
                ? resolveLocal(inherited, element.getAttributeNS(XMLConstants.XML_NS_URI, "base")) : inherited;
    }

    private static String referencePath(URI base, String reference) {
        return validatePath(resolveLocal(base, reference).getPath());
    }

    /** Decodes before normalization so encoded traversal cannot bypass root confinement. */
    private static URI resolveLocal(URI base, String reference) {
        // An empty xml:base preserves the complete inherited document URI.
        if (reference.isEmpty()) {
            return base;
        }
        URI relative = URI.create(reference);
        if (relative.isAbsolute() || relative.getRawAuthority() != null || relative.getQuery() != null
                || relative.getFragment() != null || relative.getPath() == null || relative.getPath().startsWith("/")) {
            throw new OntologyCatalogException("Catalog references must be relative local paths: " + reference);
        }
        try {
            URI resolved = base.resolve(new URI(null, null, relative.getPath(), null)).normalize();
            String path = resolved.getPath();
            if (path.contains("\\") || path.contains(":") || path.contains("%") || path.contains("?")
                    || path.contains("#") || path.chars().anyMatch(Character::isISOControl)
                    || Arrays.asList(path.split("/")).contains("..")) {
                throw new OntologyCatalogException("Catalog reference escapes or violates the classpath: " + reference);
            }
            return resolved;
        } catch (URISyntaxException e) {
            throw new OntologyCatalogException("Invalid local reference: " + reference, e);
        }
    }

    /** Validates decoded classpath names; URI references are normalized separately. */
    private static String validatePath(String path) {
        if (path == null || path.isBlank() || !path.equals(path.strip())) {
            throw new IllegalArgumentException("Catalog path must be non-blank with no surrounding whitespace");
        }
        String value = path.startsWith("/") ? path.substring(1) : path;
        if (value.contains(":") || value.contains("\\") || value.contains("?") || value.contains("#")
                || value.contains("%") || value.chars().anyMatch(Character::isISOControl)
                || Arrays.stream(value.split("/", -1)).anyMatch(s -> s.isEmpty() || s.equals(".") || s.equals(".."))) {
            throw new IllegalArgumentException("Invalid classpath catalog path: " + path);
        }
        return value;
    }

    /** Rejects remote URLs before opening streams, including remote JAR backing URLs. */
    private InputStream open(String path) throws IOException {
        URL url;
        try {
            url = ClasspathLocation.unique(classLoader, path, OntologyCatalogException::new);
        } catch (IOException e) {
            throw new OntologyCatalogException("Cannot locate resource: " + path, e);
        }
        if (url == null) {
            throw new OntologyCatalogNotFoundException("Classpath catalog not found: " + path);
        }
        URLConnection connection;
        if (localFile(url)) {
            connection = url.openConnection();
        } else if ("jar".equals(url.getProtocol())) {
            connection = url.openConnection();
            if (!(connection instanceof JarURLConnection jar) || !localFile(jar.getJarFileURL())) {
                throw new OntologyCatalogException("Catalog JAR must be local: " + path);
            }
        } else {
            throw new OntologyCatalogException("Catalog URL must be local: " + path);
        }
        connection.setUseCaches(false);
        return connection.getInputStream();
    }

    private static boolean localFile(URL url) {
        return "file".equals(url.getProtocol()) && (url.getAuthority() == null || url.getAuthority().isEmpty())
                && !url.getPath().startsWith("//");
    }

    /** Per-load traversal state; never published or shared between callers. */
    private static final class LoadState {
        private final List<OntologyCatalogEntry> entries = new ArrayList<>();
        private final Set<String> active = new LinkedHashSet<>();
        private final Set<String> visited = new LinkedHashSet<>();
    }
}
