# Publish Over FTP Plugin for Jenkins

Send build artifacts over FTP.

[![Jenkins Plugin](https://img.shields.io/jenkins/plugin/v/publish-over-ftp.svg)](https://plugins.jenkins.io/publish-over-ftp)
[![Jenkins Plugin Installs](https://img.shields.io/jenkins/plugin/i/publish-over-ftp.svg?color=blue)](https://plugins.jenkins.io/publish-over-ftp)

## Publish Over Plugin

<!-- TODO: Update link once the Publish Over documentation is moved to GitHub -->

Please read [Publish Over Plugin](https://wiki.jenkins.io/display/JENKINS/Publish+Over) documentation first.
Common configuration options will not be repeated here.


## Features

-   Send files to FTP servers
-   The plugin is "promotion aware" see
    [Promotions](https://wiki.jenkins.io/display/JENKINS/Publish+Over#PublishOver-promotions)
-   Publish to multiple servers in the "Post-build Actions"
-   Transfer complete directory structures, partial structures or just
    files
-   Option to delete all files in the remote directory before publishing
-   Use passive (PASV) or active (PORT) transfers
-   FTP can be used as a build step during the build process
-   Passwords are encrypted in the configuration files and in the UI

## Configure

#### Create host configurations in the main Jenkins configuration

From the Jenkins home page, click "Manage Jenkins" and the click on
"Configure System"

Find the FTP section (as below) and click on the "Add" button next to
"FTP Servers"  
![](docs/images/ftp_global_unconfigured.PNG)

You should now have the configuration options as below  
![](docs/images/ftp_global_configured.PNG)

Fill in Name, Hostname, Username, Password and Remote Directory. [see
Publish Over ... for common options for Host
Configurations](https://wiki.jenkins.io/display/JENKINS/Publish+Over#PublishOver-host)

##### Advanced

If you click the "Advanced..." button for a configuration, then you will
make more configuration options available (see below)  
![](docs/images/ftp_global_advanced.PNG)

[see Publish Over ... for common options for Host
Configurations](https://wiki.jenkins.io/display/JENKINS/Publish+Over#PublishOver-host)

###### Use active data mode

By default passive mode will be used to connect to the FTP Server.  
In passive mode the client initiates all connections which will allow
the client to send files through a firewall that has been configured to
refuse all inbound connections (and does not create dynamic rules).  
If you want to dissable passive mode, and have the client use PORT
commands for the server to connect to the client to retieve the files,
then you can check this box.

###### Don't make nested dirs

Do not try to create nested directories with a single MKD command  
The default behaviour when creating directories is to try to create the
target directory with single command, even if it is nested. If this
fails, the plugin will fall back to creating each directory
individually. Some FTP servers, when asked to create nested directories
will respond with a success code, but will not create the directories
correctly. This will result in directories being created in incorrect
branches of the directory tree.  
This option will not prevent the creation of nested directories, it is
just a fix for badly behaved FTP servers.

##### Click "Test Configuration".

##### Add more server configurations (if required)

##### Save

#### Configure a job to Publish Over FTP

Open a jobs main page and then click "Configure" from the left hand
menu.

Find the "Send build artifacts over FTP" checkbox in the "Post-build
Actions" section (as below) and click in the box.  
![](docs/images/ftp_publish_not_configured.PNG)

You should now have the configuration options as below  
![](docs/images/ftp_configure.png)

[see Publish Over ... for common options for
Server](https://wiki.jenkins.io/display/JENKINS/Publish+Over#PublishOver-server)

[see Publish Over ... for common options for Transfer
Sets](https://wiki.jenkins.io/display/JENKINS/Publish+Over#PublishOver-transfer)

Source files

The build will fail if you do not select any Source files to transfer

##### Advanced (Transfer Sets)

If you click the "Advanced..." button for a Transfer Set, then you will
make more configuration options available (see below)

![](docs/images/screenshot18.png)

[see Publish Over ... for common options for Transfer
Sets](https://wiki.jenkins.io/display/JENKINS/Publish+Over#PublishOver-transfer)

###### ASCII mode

Transfer the files using ASCII mode.  
This means that during the transfer, new lines and carriage returns will
be converted from the format used on the client operating system to the
format used on the servers operating system.  
Do not use this option if your Source files pattern will match any
binary files, as there is a good chance that binary files will be
corrupted during transfer.

###### Clean remote

Delete all files and directories from the remote directory before
uploading the new files.

##### Advanced (Publisher)

If you click the "Advanced..." button that is immediately below the "Add
Server" button, then you will make more configuration options available
(see below)  
![](docs/images/ftp_publish_publisher_advanced.PNG)

[see Publish Over ... for common options for
Publisher](https://wiki.jenkins.io/display/JENKINS/Publish+Over#PublishOver-publisher)

#### Options to override the default Promotion behaviour

If you are configuring an action in a promotion, new options will become
available.  
![](docs/images/ftp_promotion.PNG)

[see Publish Over ... for common options for
Promotions](https://wiki.jenkins.io/display/JENKINS/Publish+Over#PublishOver-promotions)

## Configuration as Code (JCasC)

All of the system configuration described above (FTP server host configurations and the plugin/override defaults) can be managed with the [Jenkins Configuration as Code plugin](https://plugins.jenkins.io/configuration-as-code/) instead of the UI. This requires the Configuration as Code plugin version `2117.vc05a_0b_e6b_f4e` or later.

Host configurations and defaults live under `unclassified.ftpPublisher`. A host needs a `name` and a `hostname`, everything else is optional:

```yaml
unclassified:
  ftpPublisher:
    hostConfigurations:
      - name: "primary"
        hostname: "files.example.com"
        username: "jenkins"
        encryptedPassword: "${FTP_PASSWORD}"
```

The next example sets every attribute except `trustedCertificate`, which is shown in the notes:

```yaml
unclassified:
  ftpPublisher:
    hostConfigurations:
      - name: "primary"
        hostname: "files.example.com"
        username: "jenkins"
        encryptedPassword: "${FTP_PASSWORD}"
        remoteRootDir: "artifacts/releases"
        port: 21
        timeout: 45000
        useActiveData: false
        controlEncoding: "UTF-8"
        disableMakeNestedDirs: false
        disableRemoteVerification: false
        useFtpOverTls: true
        useImplicitTls: false
    defaults:
      overrideDefaults:
        overrideInstanceConfig:
          alwaysPublishFromMaster: false
          continueOnError: false
          failOnError: true
        overrideParamPublish:
          parameterName: "FTP_PUBLISH"
        overridePublisher:
          configName: "primary"
          useWorkspaceInPromotion: false
          usePromotionTimestamp: false
          verbose: true
        overridePublisherLabel:
          label: "release"
        overrideRetry:
          retries: 4
          retryDelay: 15000
        overrideTransfer:
          sourceFiles: "target/*.zip"
          excludes: "target/*-sources.zip"
          removePrefix: "target"
          remoteDirectory: "builds"
          flatten: true
          remoteDirectorySDF: false
          cleanRemote: false
          asciiMode: false
          noDefaultExcludes: false
          makeEmptyDirs: false
          patternSeparator: "[, ]+"
```

Notes:

-   `hostConfigurations` replaces the whole list of FTP servers on every apply. Every host needs a `name` and a `hostname`; a host without one is rejected and the configuration is left unchanged. Give every host its own name: jobs look a host up by name, so they only reach the first of two hosts with the same name.
-   `port` and `timeout` take the same defaults as the UI when omitted: `21` and `300000` (milliseconds). `timeout: 0` is kept as written and disables the timeout. A `port` outside 1 to 65535, a negative `timeout`, and a number or `true`/`false` value that cannot be read (for example `port: "ftp"` or `useFtpOverTls: "enabled"`) are rejected.
-   `useImplicitTls: true` only has an effect together with `useFtpOverTls: true`, and is rejected without it. `trustedCertificate` takes the PEM text of a server certificate to trust. Write it as a literal block (`|`), which keeps the line breaks:

    ```yaml
            useFtpOverTls: true
            trustedCertificate: |
              -----BEGIN CERTIFICATE-----
              MIIB...
              -----END CERTIFICATE-----
    ```

-   `encryptedPassword` accepts plain text (encrypted on save) or a [JCasC secret source](https://github.com/jenkinsci/configuration-as-code-plugin/blob/master/docs/features/secrets.adoc) reference such as `${FTP_PASSWORD}` so the credential isn't committed in plain text. When exporting the current configuration with the "View Configuration" feature, the password is emitted back as an already-encrypted value and never in plain text. An exported value can only be decrypted by the controller that exported it, so use a secret source reference in YAML that is shared between controllers.
-   JCasC replaces a secret source reference that it cannot resolve with an empty string and logs a warning. Make sure that `${FTP_PASSWORD}` is defined, otherwise the host is saved with an empty password.
-   JCasC resolves `${...}` in every string when it loads the YAML. To pass a build variable through to the jobs in `overrideTransfer` (for example in `remoteDirectory`), escape it as `^${BUILD_NUMBER}`.
-   Quote text values. JCasC ignores an unquoted value that YAML reads as a decimal number, such as `1.5` or `1e3`.
-   `defaults` accepts either `pluginDefaults: {}` (use the global publish-over defaults unchanged) or `overrideDefaults:` (override one or more of the six option groups shown above) - only set the groups, and the fields inside a group, that you want to override. The rest fall back to the plugin defaults.
-   A key that the YAML leaves out is not changed. Without `hostConfigurations` the FTP servers already configured on the controller are kept, including after the `ftpPublisher` section is removed from the YAML. Use `hostConfigurations: []` to remove them all.

## Release Notes

See the [changelog](./CHANGELOG.md).
