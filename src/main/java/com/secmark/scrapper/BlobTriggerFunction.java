package com.secmark.scrapper;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.xml.parsers.ParserConfigurationException;

import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestTemplate;
import org.xml.sax.SAXException;

import com.amazonaws.auth.DefaultAWSCredentialsProviderChain;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3Client;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import com.amazonaws.services.s3.event.S3EventNotification;
import com.amazonaws.services.s3.model.GetObjectRequest;
import com.amazonaws.services.s3.model.S3Object;
import com.amazonaws.util.IOUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import com.secmark.scrapper.api.service.DuplicateFoundException;
import com.secmark.scrapper.api.service.PdfScrapper;
import com.secmark.scrapper.api.vo.FinalResult;
import com.secmark.scrapper.api.vo.PdfScrapperResult;
import com.secmark.scrapper.api.vo.RestVo;

/**
 * AWS S3 trigger and shared local-parser entry point.
 */
public class BlobTriggerFunction implements RequestHandler<S3EventNotification, Context> {

    private final static Logger logger = LoggerFactory.getLogger(BlobTriggerFunction.class);
    private static final boolean RUN_SINGLE_FILE = true; // Set true to run msain() on one PDF.
    // Local extraction diagnostics: choose one parser and set its page (1-based); 0 prints every page.
    private static final boolean PRINT_TABULA = false;
    private static final boolean PRINT_ITEXT = false;
    private static final int DEBUG_PAGE = 1;
    private static final String LOCAL_MODIFICATION_FOLDER = "C:\\Users\\mahek\\Downloads\\fyers\\CLOSURE_PDFS_1790835391\\";
    private static final String LOCAL_MODIFICATION_FILE = LOCAL_MODIFICATION_FOLDER + "OIAPS3696L_1790835380.pdf";

    private AmazonS3 amazonS3Client;

    private AmazonS3 getAmazonS3Client() {
        if (amazonS3Client == null) {
            AmazonS3ClientBuilder s3ClientBuilder = AmazonS3Client.builder();
            s3ClientBuilder.setCredentials(new DefaultAWSCredentialsProviderChain());
            amazonS3Client = s3ClientBuilder.build();
        }
        return amazonS3Client;
    }

    @Override
    public Context handleRequest(S3EventNotification s3EventNotification, Context context) {
        LambdaLogger logger = context.getLogger();
        logger.log("Secmark: Aug24 Received event from s3 bucket >> {}" + s3EventNotification.toJson());
        S3EventNotification.S3EventNotificationRecord eventNotificationRecord =
                s3EventNotification.getRecords().get(0);
        S3EventNotification.S3Entity s3Entity = eventNotificationRecord.getS3();
        String bucketName = s3Entity.getBucket().getName();
        logger.log("Secmark: Aug24 Bucket name >>" + bucketName);
        String s3key = s3Entity.getObject().getKey();
        logger.log("S3 key >> " + s3key);
        if(s3key!=null && s3key.contains(".json")) {
        	logger.log("Secmark: Aug24 Ignoring S3 key >> " + s3key);
        	return null;
        }
        try {
        	logger.log(" Secmark: Aug24 Before S3 bucket access ");
            S3Object s3Object = getAmazonS3Client().getObject(new GetObjectRequest(bucketName, s3key));
            logger.log("Secmark: Aug24S3 bucket access successful");
            try (InputStream inputStream = s3Object.getObjectContent()) {
                String json = this.parsePdf(logger, s3key, IOUtils.toByteArray(inputStream),
						"http://bajaj-kyc-web-env.bajajbroking.in/secmark-api/v1/kycdata", "bajaj-kyc-pdf-files", "bajaj-kyc-pdf-files", true);
            }
        } catch (Exception ex) {
        	logger.log("Exeption found while handleRequest "+ex.getMessage() );
        	ex.printStackTrace();
        }
        return null;
    }

    private String parsePdf(LambdaLogger logger, String key, byte[] pdfBytes,String url,String sourceContainerName,String destinationContainerName, boolean cloudTriggered) {
    	//logger.log("Secmark: Aug24 Started scrapper for {} "+key);
        String json =null;
        FinalResult finalResult=new FinalResult();
        finalResult.setFilename(FilenameUtils.getBaseName(key));
        try {
            PdfScrapper pdfScrapper = new PdfScrapper();
            //logger.log("Secmark: Aug24 Started scrap() for {} "+ key);
            PdfScrapperResult result = cloudTriggered
                    ? pdfScrapper.scrap(pdfBytes, finalResult.getFilename())
                    : pdfScrapper.scrapLocal(pdfBytes, finalResult.getFilename());
            //logger.log(" Secmark: Aug24 Ended scrap() for {} "+ key);
            PdfFieldSanitizer.sanitize(result, pdfBytes);

            String resultString = new Gson().toJson(result);
            finalResult.setResult(resultString);
            if (Boolean.getBoolean("parser.debug")) {
                logger.log("\n Secmark: Aug24 Sending Result to store in DB  " + resultString);
            }
            //this.post(resultString,key,url,sourceContainerName,destinationContainerName);
        } catch (DuplicateFoundException e) {
            logger.log("DuplicateFoundException Error while scrapping for file " + key + e);
            PdfScrapperResult result = new PdfScrapperResult();
            result.setErrorMessage("Already Processed");
            String resultString = new Gson().toJson(result);
            finalResult.setFilename(finalResult.getFilename() + "_dupl");
            finalResult.setResult(resultString);

            //	throw new RuntimeException(e);
        } catch (ParserConfigurationException | SAXException | IOException e) {
            if (Boolean.getBoolean("parser.debug")) e.printStackTrace();
            if (cloudTriggered || Boolean.getBoolean("parser.debug")) {
                logger.log("Error while scrapping " + key + ": " + e.getMessage());
            }
            PdfScrapperResult result = new PdfScrapperResult();
            result.setErrorMessage(e.getMessage());
            String resultString = new Gson().toJson(result);
            finalResult.setResult(resultString);
            //	throw new RuntimeException(e);
        } catch (Exception e) {
            if (Boolean.getBoolean("parser.debug")) e.printStackTrace();
            if (cloudTriggered || Boolean.getBoolean("parser.debug")) {
                logger.log("Error while scrapping " + key + ": " + e.getMessage());
            }
            PdfScrapperResult result = new PdfScrapperResult();
            result.setErrorMessage(e.getMessage());
            String resultString = new Gson().toJson(result);
            finalResult.setResult(resultString);
            //	throw new RuntimeException(e);
        }
        json = new Gson().toJson(finalResult);
        return json;
    }

    private void post(final String json, final String key, final String url, final String sourceContainerName, final String destinationContainerName) {
        RestTemplate restTemplate = new RestTemplate();
        RestVo restVo = new RestVo();
        restVo.setFilename(FilenameUtils.getBaseName(key));
        restVo.setFilePath(FilenameUtils.getPath(key));
        restVo.setResult(json);
        try {
            String response = restTemplate.postForObject(url, restVo,String.class);
            logger.info("Received response from keycdata api , {} ", response);
        } catch (Exception e) {
            logger.error("Error received from api while sending result to store in db", e);
        }
    }

    public static void main(String[] args) {
        configureParserDebug();
        if (RUN_SINGLE_FILE) {
            msain(args);
            return;
        }

        BlobTriggerFunction function = new BlobTriggerFunction();
        ObjectMapper objectMapper = new ObjectMapper();
        LambdaLogger localLogger = new LambdaLogger() {
            @Override
            public void log(String message) {
                System.out.println(message);
            }

            @Override
            public void log(byte[] message) {
                // No byte-array diagnostics in the local folder runner.
            }
        };

        File folder = new File(LOCAL_MODIFICATION_FOLDER);
        List<File> files = findPdfFiles(folder);
        if (files.isEmpty()) {
            System.out.println("No PDF files found in " + LOCAL_MODIFICATION_FOLDER);
            return;
        }

        for (File file : files) {
            String fileName = FilenameUtils.getBaseName(file.getName());
            try (InputStream input = new FileInputStream(file)) {
                byte[] bytes = IOUtils.toByteArray(input);
                String json = function.parsePdf(localLogger, fileName, bytes,
                        "http://localhost:8089/v1/kycdata", "prdups", "prdups", false);
                JsonNode wrapper = objectMapper.readTree(json);
                JsonNode parsed = objectMapper.readTree(wrapper.path("result").asText());
                String jsonFileName = FilenameUtils.getBaseName(file.getName()) + ".json";
                System.out.println("=== " + jsonFileName + " ===");
                System.out.println(objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(
                        PdfJsonNormalizer.toFieldArrayJson(parsed, file.getName(), file.getParentFile().getName())));
                String error = parsed.path("errorMessage").asText("");
                if (!error.isBlank()) {
                    System.out.println("Skipped " + fileName + ": " + error);
                } else {
                    System.out.println("Processed " + fileName + " (" + parsed.path("fieldResults").size()
                            + " fields, " + parsed.path("totalPages").asInt() + " pages)");
                }
            } catch (Exception e) {
                System.out.println("Error processing " + fileName + ": " + e.getMessage());
                if (Boolean.getBoolean("parser.debug")) e.printStackTrace();
            }
        }
    }

    private static List<File> findPdfFiles(File directory) {
        List<File> pdfFiles = new ArrayList<>();
        File[] entries = directory.listFiles();
        if (entries == null) return pdfFiles;

        for (File entry : entries) {
            if (entry.isDirectory()) {
                pdfFiles.addAll(findPdfFiles(entry));
            } else if (entry.isFile() && entry.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                pdfFiles.add(entry);
            }
        }
        pdfFiles.sort((left, right) -> left.getAbsolutePath().compareToIgnoreCase(right.getAbsolutePath()));
        return pdfFiles;
    }


    public static void msain(String[] args) {
        configureParserDebug();
        BlobTriggerFunction this1=new BlobTriggerFunction();
        try{
            LambdaLogger logger=new LambdaLogger() {
                @Override
                public void log(String message) {
                    System.out.println(message);
                }

                @Override
                public void log(byte[] message) {

                }
            };
            File file = new File(LOCAL_MODIFICATION_FILE);
            String fileName = FilenameUtils.getBaseName(file.getName());
            try (InputStream is = new FileInputStream(file)) {
                byte[] bytes = IOUtils.toByteArray(is);
                String json = this1.parsePdf(logger, fileName, bytes, "http://localhost:8089/v1/kycdata", "prdups", "prdups", false);
                JsonNode wrapper = new ObjectMapper().readTree(json);
                JsonNode parsed = new ObjectMapper().readTree(wrapper.path("result").asText());
                System.out.println(new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(
                        PdfJsonNormalizer.toFieldArrayJson(parsed, file.getName(), file.getParentFile().getName())));
            }

        }catch (Exception e){
            e.printStackTrace();
        }

    }

    private static void configureParserDebug() {
        System.setProperty("tabula.debug", System.getProperty("tabula.debug", Boolean.toString(PRINT_TABULA)));
        System.setProperty("itext.debug", System.getProperty("itext.debug", Boolean.toString(PRINT_ITEXT)));
        System.setProperty("parser.debug.page", System.getProperty("parser.debug.page", Integer.toString(DEBUG_PAGE)));
    }

    /** Internal extraction details are not included in the persisted JSON. */
    public record LocalParseResult(JsonNode output, JsonNode rawFields) { }

    public JsonNode parseLocal(String fileName, byte[] bytes, String sourceFolder) throws IOException {
        return parseLocalDetailed(fileName, bytes, sourceFolder).output();
    }

    public LocalParseResult parseLocalDetailed(String fileName, byte[] bytes, String sourceFolder) throws IOException {
        LambdaLogger silent = new LambdaLogger() {
            public void log(String message) { }
            public void log(byte[] message) { }
        };
        ObjectMapper mapper = new ObjectMapper();
        String result = parsePdf(silent, FilenameUtils.getBaseName(fileName), bytes, null, null, null, false);
        JsonNode parsed = mapper.readTree(mapper.readTree(result).path("result").asText());
        if (parsed.hasNonNull("errorMessage") || parsed.path("templateName").asText("").isBlank())
            throw new IOException("PDF parsing failed or template not recognized");
        JsonNode normalized = PdfJsonNormalizer.toFieldArrayJson(parsed, fileName, sourceFolder);
        boolean hasExtractedValue = false;
        for (JsonNode field : normalized.path("fields")) {
            if (field.hasNonNull("oldValue") && !field.path("oldValue").asText().isBlank()
                    || field.hasNonNull("newValue") && !field.path("newValue").asText().isBlank()) {
                hasExtractedValue = true;
                break;
            }
        }
        if (!hasExtractedValue) throw new IOException("No normalized PDF fields found");
        return new LocalParseResult(normalized, parsed.path("fieldResults"));
    }

}
