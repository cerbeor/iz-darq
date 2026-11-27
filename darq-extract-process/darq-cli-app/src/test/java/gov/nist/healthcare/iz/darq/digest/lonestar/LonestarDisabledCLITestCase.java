package gov.nist.healthcare.iz.darq.digest.lonestar;

import gov.nist.healthcare.iz.darq.adf.module.sqlite.SqliteADFReader;
import gov.nist.healthcare.iz.darq.digest.common.CLITestRunnerUtils;
import gov.nist.healthcare.iz.darq.digest.common.SQLiteADFTestUtils;
import gov.nist.healthcare.iz.darq.digest.mock.LowercaseMvxReportMock;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertTrue;

public class LonestarDisabledCLITestCase {

	static TemporaryFolder folder = new TemporaryFolder();
	static SqliteADFReader reader;
	static LowercaseMvxReportMock mock;
	static CLITestRunnerUtils utils;
	static SQLiteADFTestUtils sqliteAdfHelper;

	@BeforeClass
	public static void setup() throws Exception {
		folder.create();
		mock = LowercaseMvxReportMock.get();
		mock.configurationPayload.setUseLonestarForecaster(false);
		utils = new CLITestRunnerUtils(mock, folder);
		sqliteAdfHelper = new SQLiteADFTestUtils();
		utils.createFiles();
		utils.runCLI();
		reader = sqliteAdfHelper.readADF(utils.getCryptoKey(), folder);
		assertTrue(reader.isReady() && reader.isOpen());
	}

	@Test
	public void configurationPayloadRoundTripsWithLonestarDisabled() throws Exception {
		org.junit.Assert.assertEquals(mock.getConfigurationPayload(), reader.getConfigurationPayload());
		org.junit.Assert.assertFalse(reader.getConfigurationPayload().getUseLonestarForecaster());
	}

	@AfterClass
	public static void tearDown() throws Exception {
		if (reader != null) {
			reader.close();
		}
		folder.delete();
	}
}
