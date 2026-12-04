package gov.nist.healthcare.iz.darq.digest.lonestar;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import gov.nist.healthcare.iz.darq.digest.app.CLIApp;
import gov.nist.healthcare.iz.darq.digest.common.CLITestRunnerUtils;
import gov.nist.healthcare.iz.darq.digest.mock.LowercaseMvxReportMock;
import org.immregistries.mqe.validator.engine.RulePairBuilder;
import org.immregistries.mqe.validator.engine.rules.patient.VaccineEvaluationLonestar;
import org.immregistries.mqe.validator.engine.rules.patient.VaccineEvaluationStepIntoCDSi;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

/*
	Checks which vaccine evaluation engine the CLI actually configures in MQE.

	The MQE validator is a JVM-wide singleton, so before each run the engine is forced to the
	OPPOSITE of the expected one. The assertion can then only pass if the CLI run itself
	selected the engine; it cannot pass because of MQE's own default or a previous test.
 */
public class VaccineEvaluationEngineCLITestCase {

	private static final String LONESTAR_FIELD = "useLonestarForecaster";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@After
	public void resetEngine() {
		RulePairBuilder.INSTANCE.useVaccineEvaluation(RulePairBuilder.DEFAULT_VACCINE_EVALUATION);
	}

	@Test
	public void stepIntoCDSiIsUsedByDefault() throws Exception {
		CLITestRunnerUtils utils = new CLITestRunnerUtils(LowercaseMvxReportMock.get(), folder);
		utils.createFiles();
		removeLonestarFieldFromConfigurationFile(utils.getConfigurationFilePath().toFile());

		RulePairBuilder.INSTANCE.useVaccineEvaluation(VaccineEvaluationLonestar.class);
		utils.runCLI();

		assertEquals(VaccineEvaluationStepIntoCDSi.class, RulePairBuilder.INSTANCE.getVaccineEvaluation());
	}

	@Test
	public void lonestarIsUsedWithLsvfFlag() throws Exception {
		CLITestRunnerUtils utils = new CLITestRunnerUtils(LowercaseMvxReportMock.get(), folder);
		utils.createFiles();
		removeLonestarFieldFromConfigurationFile(utils.getConfigurationFilePath().toFile());

		RulePairBuilder.INSTANCE.useVaccineEvaluation(VaccineEvaluationStepIntoCDSi.class);
		utils.runCLI("-" + CLIApp.LONESTAR_OPT);

		assertEquals(VaccineEvaluationLonestar.class, RulePairBuilder.INSTANCE.getVaccineEvaluation());
	}

	// Simulates a configuration file that does not mention the Lonestar option at all,
	// e.g. one exported before the option existed.
	private void removeLonestarFieldFromConfigurationFile(File configuration) throws Exception {
		ObjectMapper mapper = new ObjectMapper();
		ObjectNode json = (ObjectNode) mapper.readTree(configuration);
		json.remove(LONESTAR_FIELD);
		mapper.writeValue(configuration, json);
		assertFalse(mapper.readTree(configuration).has(LONESTAR_FIELD));
	}
}
