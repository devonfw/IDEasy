package com.devonfw.tools.ide.tool.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.devonfw.tools.ide.cache.CachedValue;
import com.devonfw.tools.ide.context.IdeContext;
import com.devonfw.tools.ide.tool.AbstractToolCommandlet;
import com.devonfw.tools.ide.tool.mvn.MvnRepository;
import com.devonfw.tools.ide.tool.npm.NpmRepository;
import com.devonfw.tools.ide.url.model.file.UrlDownloadFileMetadata;
import com.devonfw.tools.ide.version.VersionIdentifier;
import com.devonfw.tools.ide.version.VersionParseMode;

/**
 * Extends {@link AbstractToolRepository} for artifact repository like {@link MvnRepository} or {@link NpmRepository}.
 *
 * @param <A> type of the {@link SoftwareArtifact}.
 * @param <M> type of the {@link UrlDownloadFileMetadata}.
 */
public abstract class ArtifactToolRepository<A extends SoftwareArtifact, M extends UrlDownloadFileMetadata> extends AbstractToolRepository {

  private static final Logger LOG = LoggerFactory.getLogger(ArtifactToolRepository.class);

  private final Map<A, CachedValue<List<VersionIdentifier>>> versionCache;

  /**
   * The constructor.
   *
   * @param context the owning {@link IdeContext}.
   */
  public ArtifactToolRepository(IdeContext context) {

    super(context);
    this.versionCache = new HashMap<>();
  }

  @Override
  public List<String> getSortedEditions(String tool) {

    return List.of(tool);
  }

  @Override
  public List<VersionIdentifier> getSortedVersions(String tool, String edition, AbstractToolCommandlet toolCommandlet) {

    A artifact = resolveArtifact(tool, edition, null, toolCommandlet);
    CachedValue<List<VersionIdentifier>> cachedValue = this.versionCache.computeIfAbsent(artifact,
        a -> new CachedValue<>(() -> computeSortedVersions(artifact)));
    return cachedValue.get();
  }

  private List<VersionIdentifier> computeSortedVersions(A artifact) {

    List<VersionIdentifier> versions = fetchVersions(artifact);
    versions.sort(Comparator.reverseOrder());
    return versions;
  }

  /**
   * @param tool the {@link AbstractToolCommandlet#getName() tool name}.
   * @param edition the {@link AbstractToolCommandlet#getConfiguredEdition()  tool edition}.
   * @param version the {@link SoftwareArtifact#getVersion() tool version} or {@code null} if undefined.
   * @param toolCommandlet the {@link AbstractToolCommandlet}.
   * @return the resolved {@link SoftwareArtifact}.
   */
  protected abstract A resolveArtifact(String tool, String edition, VersionIdentifier version, AbstractToolCommandlet toolCommandlet);

  /**
   * @param artifact the {@link SoftwareArtifact}.
   * @return the list of {@link VersionIdentifier}s sorted in descending order.
   */
  protected abstract List<VersionIdentifier> fetchVersions(A artifact);

  /**
   * @param versionNames the {@link Collection} with the versions as {@link String}.
   * @param artifact the owning {@link SoftwareArtifact}.
   * @return the {@link List} of parsed {@link VersionIdentifier}.
   */
  protected List<VersionIdentifier> parseVersions(Collection<String> versionNames, A artifact) {

    List<VersionIdentifier> versions = new ArrayList<>(versionNames.size());
    for (String versionName : versionNames) {
      parseVersion(versionName, artifact, versions);
    }
    return versions;
  }

  /**
   * @param versionName the versions as {@link String}.
   * @param artifact the owning {@link SoftwareArtifact}.
   */
  protected void parseVersion(String versionName, A artifact, Collection<VersionIdentifier> versions) {

    VersionParseMode mode = artifact.getVersionParseMode();
    VersionIdentifier version = VersionIdentifier.ofOptional(versionName, mode);
    if (version != null) {
      versions.add(version);
    } else {
      LOG.warn("Skipping invalid version '{}' for package '{}': could not be parsed to a version", versionName, artifact);
    }
  }

  @Override
  protected M getMetadata(String tool, String edition, VersionIdentifier version, AbstractToolCommandlet toolCommandlet) {

    A artifact = resolveArtifact(tool, edition, version, toolCommandlet);
    return getMetadata(artifact, tool, edition);
  }

  /**
   * @param artifact the {@link SoftwareArtifact} to resolve.
   * @param tool the {@link AbstractToolCommandlet#getName() tool name}.
   * @param edition the {@link AbstractToolCommandlet#getConfiguredEdition()  tool edition}.
   * @return the resolved {@link UrlDownloadFileMetadata}.
   */
  public abstract M getMetadata(A artifact, String tool, String edition);

}
