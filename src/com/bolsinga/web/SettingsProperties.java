package com.bolsinga.web;

import java.io.*;
import java.util.*;

public class SettingsProperties implements com.bolsinga.web.Settings {
  private final Properties fProperties;
  private final com.bolsinga.web.Settings.Image fLogoImage;

  public static com.bolsinga.web.Settings create(final String sourceFile) throws com.bolsinga.web.WebException {
    Properties properties = null;
    try (InputStream is = new FileInputStream(sourceFile)) {
      try {
        properties = new Properties();

        properties.load(is);
      } catch (IOException e) {
        StringBuilder sb = new StringBuilder();
        sb.append("Can't load properties settings file: ");
        sb.append(sourceFile);
        throw new WebException(sb.toString(), e);
      }
    } catch (IOException e) {
      StringBuilder sb = new StringBuilder();
      sb.append("Can't find settings file: ");
      sb.append(sourceFile);
      throw new WebException(sb.toString(), e);
    }

    return new SettingsProperties(properties);
  }

  private static com.bolsinga.web.Settings.Image createImage(final Properties properties, final String imageKeyName) {
    final String location = properties.getProperty(imageKeyName + ".location");
    final int width = Integer.parseInt(properties.getProperty(imageKeyName + ".width"));
    final int height = Integer.parseInt(properties.getProperty(imageKeyName + ".height"));
    final String alt = properties.getProperty(imageKeyName + ".alt");
    return com.bolsinga.web.Settings.Image.createImage(location, width, height, alt);
  }

  private SettingsProperties(final Properties properties) {
    fProperties = properties;
    fLogoImage = createImage(properties, "logoImage");
  }

  // Null if the property is missing or blank.
  private String getOptionalProperty(final String key) {
    String value = fProperties.getProperty(key);
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  public String getContact() {
    return fProperties.getProperty("contact");
  }
  
  public String getIco() {
    return fProperties.getProperty("ico");
  }

  public String getWebClipIcon() {
    return fProperties.getProperty("webClipIcon");
  }

  public String getLargeImage() {
    return fProperties.getProperty("largeImage");
  }

  public String getAppleAppID() {
    return getOptionalProperty("appleAppID");
  }

  public String getAppClipBundleID() {
    return getOptionalProperty("appClipBundleID");
  }

  public Image getLogoImage() {
    return fLogoImage;
  }

  public String getCssFile() {
    return fProperties.getProperty("cssFile");
  }

  public String getRssFile() {
    return fProperties.getProperty("rssFile");
  }

  public int getDiaryCount() {
    return Integer.parseInt(fProperties.getProperty("diaryCount"));
  }

  public int getRecentCount() {
    return Integer.parseInt(fProperties.getProperty("recentCount"));
  }

  public String getRoot() {
    return fProperties.getProperty("root");
  }

  public String getRssDescription() {
    return fProperties.getProperty("rssDescription");
  }

  public String getIcalName() {
    return fProperties.getProperty("icalName");
  }

  public String getLinksTitle() {
    return fProperties.getProperty("linksTitle");
  }

  public String getFriendsTitle() {
    return fProperties.getProperty("friendsTitle");
  }

  public int getShowTime() {
    return Integer.parseInt(fProperties.getProperty("showTime"));
  }

  public int getCopyrightStartYear() {
    return Integer.parseInt(fProperties.getProperty("copyrightStartYear"));
  }

  public int getDiaryEntryTime() {
    return Integer.parseInt(fProperties.getProperty("diaryEntryTime"));
  }

  public String getDiaryJsonFile() {
    return fProperties.getProperty("diaryJsonFile");
  }

  public String getMusicJsonFile() {
    return fProperties.getProperty("musicJsonFile");
  }

  public String getShowsJsonFile() {
    return fProperties.getProperty("showsJsonFile");
  }
}
