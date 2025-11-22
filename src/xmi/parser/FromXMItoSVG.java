package xmi.parser;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.*;
import org.eclipse.emf.ecore.resource.*;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
public class FromXMItoSVG {
    public static void main(String[] args) {
        String ecorePath = "D:\\program\\eclipse-workspace-idm\\tp1\\model\\LDP.ecore";
        String xmiPath   = "D:\\program\\eclipse-workspace-idm\\tp1\\model\\Processus.xmi";
        Path outputDir = Paths.get("output");
        Path svgFile = outputDir.resolve("processus.svg");
        try {
            ResourceSet resourceSet = new ResourceSetImpl();
            resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
                       .put("xmi", new XMIResourceFactoryImpl());
            resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
                       .put("ecore", new XMIResourceFactoryImpl());
            Resource ecoreRes = resourceSet.getResource(URI.createFileURI(ecorePath), true);
            EPackage ePackage = (EPackage) ecoreRes.getContents().get(0);
            resourceSet.getPackageRegistry().put(ePackage.getNsURI(), ePackage);
            Resource xmiRes = resourceSet.getResource(URI.createFileURI(xmiPath), true);
            if (xmiRes.getContents().isEmpty()) {
                System.err.println("Le fichier XMI est vide!");
                return;
            }
            EObject processus = xmiRes.getContents().get(0);
            // Extraire les elements
            List<EObject> orderedElements = orderElements(processus);
            // Generer le SVG 
            generateSvg(orderedElements, svgFile);

            System.out.println("SVG genere avec succes : " + svgFile.toAbsolutePath());

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static List<EObject> orderElements(EObject processus) {
        EObject debut = null;
        EObject fin = null;
        List<EObject> activites = new ArrayList<>();
        for (EObject e : processus.eContents()) {
            String type = e.eClass().getName().toLowerCase();
            switch (type) {
                case "debut" -> debut = e;
                case "fin" -> fin = e;
                case "activite", "activites" -> activites.add(e);
            }
        }
        if (debut == null || fin == null) {
            throw new RuntimeException("Le modèle ne contient pas de Debut ou de Fin !");
        }
        EObject current = getReference(debut, "reference");
        if (current == null) {
            throw new RuntimeException("Impossible de trouver l'activite de debut !");
        }
        List<EObject> ordered = new ArrayList<>();
        ordered.add(debut);
        while (current != null) {
            ordered.add(current);
            current = getReference(current, "suivante");
        }
        ordered.add(fin);
        return ordered;
    }
    private static EObject getReference(EObject obj, String featureName) {
        EStructuralFeature feature = obj.eClass().getEStructuralFeature(featureName);
        if (feature != null) {
            Object val = obj.eGet(feature);
            if (val instanceof EObject) return (EObject) val;
        }
        return null;
    }

    private static void generateSvg(List<EObject> elements, Path svgFile) throws IOException {
        int startX = 100;
        int y = 200;
        int spacing = 180;
        StringBuilder svg = new StringBuilder();
        svg.append("<?xml version='1.0' encoding='UTF-8'?>\n");
        svg.append("<svg xmlns='http://www.w3.org/2000/svg' width='2000' height='400'>\n");
        // Definir fleche 
        svg.append("  <defs>\n");
        svg.append("    <marker id='arrow' markerWidth='10' markerHeight='10' refX='8' refY='3' orient='auto'>\n");
        svg.append("      <path d='M0,0 L0,6 L9,3 z' fill='black'/>\n");
        svg.append("    </marker>\n");
        svg.append("  </defs>\n");
        // Styles 
        svg.append("  <style>\n");
        svg.append("    .text { font-family: Verdana; font-size: 14px; }\n");
        svg.append("  </style>\n");
        for (int i = 0; i < elements.size(); i++) {
            EObject obj = elements.get(i);
            String type = obj.eClass().getName().toLowerCase();
            String label = type;
            EStructuralFeature nomFeat = obj.eClass().getEStructuralFeature("nom");
            if (nomFeat != null) {
                Object val = obj.eGet(nomFeat);
                if (val != null) label = val.toString();
            }
            int centerX = startX + i * spacing;
            int leftX = centerX - 50;
            int rightX = centerX + 50;
            switch (type) {
                case "debut" -> {
                    svg.append(circle(centerX, y, 30, "white"));
                    svg.append(text(centerX, y + 5, "Start"));
                }
                case "fin" -> {
                    svg.append(circle(centerX, y, 30, "white"));
                    svg.append(text(centerX, y + 5, "End"));
                }
                default -> {
                    svg.append(rect(leftX, y - 25, 100, 50, "skyblue", 10));
                    svg.append(text(centerX, y + 5, label));
                }
            }
            // Les  fleche vers le suivant
            if (i < elements.size() - 1) {
                EObject next = elements.get(i + 1);
                String nextType = next.eClass().getName().toLowerCase();
                int x1 = (type.equals("debut") || type.equals("fin")) ? centerX + 30 : rightX;
                int x2 = (nextType.equals("debut") || nextType.equals("fin")) ? (startX + (i + 1) * spacing) - 30
                        : (startX + (i + 1) * spacing) - 50;
                svg.append(String.format(
                        "  <line x1='%d' y1='%d' x2='%d' y2='%d' stroke='black' stroke-width='1.5' marker-end='url(#arrow)' />\n",
                        x1, y, x2, y));
            }
        }
        svg.append("</svg>\n");
        if (!Files.exists(svgFile.getParent())) Files.createDirectories(svgFile.getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(svgFile, StandardCharsets.UTF_8)) {
            writer.write(svg.toString());
        }
    }
    // Helpers pour SVG
    private static String circle(int cx, int cy, int r, String color) {
        return String.format("  <circle cx='%d' cy='%d' r='%d' fill='%s' stroke='black'/>\n", cx, cy, r, color);
    }
    private static String rect(int x, int y, int width, int height, String color, int rx) {
        return String.format("  <rect x='%d' y='%d' width='%d' height='%d' fill='%s' stroke='black' rx='%d'/>\n",
                x, y, width, height, color, rx);
    }
    private static String text(int x, int y, String content) {
        return String.format("  <text class='text' x='%d' y='%d' text-anchor='middle'>%s</text>\n",
                x, y, escapeXml(content));
    }
    private static String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
